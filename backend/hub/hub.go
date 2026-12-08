package hub

import (
	"encoding/json"
	"errors"
	"sync"
	"time"

	"github.com/gorilla/websocket"
)

// outboxFrames is how many frames may wait for one slow connection. A connection that falls this
// far behind is cut instead of being waited for: it reconnects and is brought up to date by the
// welcome, and nobody else's music waits on its bad network.
const outboxFrames = 32

// writeTimeout bounds one write to a peer that stopped reading.
const writeTimeout = 5 * time.Second

// ErrSlowConsumer is returned when a connection's outbox is full and it is being cut.
var ErrSlowConsumer = errors.New("connection too slow")

// SafeConn wraps *websocket.Conn. Frames are queued and written, in the order they were queued, by
// one goroutine per connection, so queuing never waits on the network: a caller holding a party's
// lock can hand a frame to every member and carry on. That order is the order of the party's own
// changes, which is what keeps one member from seeing a newer state before an older one.
type SafeConn struct {
	conn *websocket.Conn

	mu     sync.Mutex // guards closed and sending on out
	closed bool
	out    chan []byte
	// closeFrame, when set by CloseWith, is sent once everything queued has been written.
	closeFrame []byte
}

func NewSafeConn(conn *websocket.Conn) *SafeConn {
	s := &SafeConn{conn: conn, out: make(chan []byte, outboxFrames)}
	go s.writeLoop()
	return s
}

// PingInterval is how often the server pings each socket. Every WebSocket client answers a ping
// with a pong on its own (it is part of the protocol, not of any app), so a reader that extends
// its deadline on each pong notices a connection that died without a FIN — a phone that lost its
// network, a NAT that forgot the mapping — within a couple of intervals instead of the many
// minutes TCP takes to give up. A var so tests can shorten it.
var PingInterval = 25 * time.Second

// writeLoop is the only writer of the socket. After Close it still delivers what was queued (a
// "bye" sent just before the close must arrive), then closes the connection.
func (s *SafeConn) writeLoop() {
	ticker := time.NewTicker(PingInterval)
	defer ticker.Stop()
	failed := false
	for {
		select {
		case frame, open := <-s.out:
			if !open {
				if s.closeFrame != nil && !failed {
					_ = s.conn.WriteControl(websocket.CloseMessage, s.closeFrame, time.Now().Add(time.Second))
				}
				_ = s.conn.Close()
				return
			}
			if failed {
				continue // drain, so nothing is left blocked on the channel
			}
			_ = s.conn.SetWriteDeadline(time.Now().Add(writeTimeout))
			if err := s.conn.WriteMessage(websocket.TextMessage, frame); err != nil {
				failed = true
				_ = s.conn.Close() // ends the read loop, which cleans up
			}
		case <-ticker.C:
			if failed {
				continue
			}
			if err := s.conn.WriteControl(websocket.PingMessage, nil, time.Now().Add(writeTimeout)); err != nil {
				failed = true
				_ = s.conn.Close()
			}
		}
	}
}

// CloseWith sends a close frame with code and reason after whatever is already queued, then
// closes. Clients read the code to tell an ending they must accept (the party is gone) from a
// drop they should heal by reconnecting.
func (s *SafeConn) CloseWith(code int, reason string) {
	s.mu.Lock()
	if s.closed {
		s.mu.Unlock()
		return
	}
	s.closed = true
	// Read by the write loop only after it has drained the channel, which the close below
	// orders after this write: the close frame goes out after every frame queued before it.
	s.closeFrame = websocket.FormatCloseMessage(code, reason)
	close(s.out)
	s.mu.Unlock()
}

// WriteBytes queues an already-encoded text frame.
func (s *SafeConn) WriteBytes(frame []byte) error {
	s.mu.Lock()
	if s.closed {
		s.mu.Unlock()
		return errors.New("connection closed")
	}
	select {
	case s.out <- frame:
		s.mu.Unlock()
		return nil
	default:
	}
	// Full: this peer is not keeping up. Stop queueing for it and let it reconnect.
	s.closed = true
	close(s.out)
	s.mu.Unlock()
	return ErrSlowConsumer
}

func (s *SafeConn) WriteJSON(v interface{}) error {
	frame, err := json.Marshal(v)
	if err != nil {
		return err
	}
	return s.WriteBytes(frame)
}

// Close stops accepting frames, delivers those already queued, and closes the connection.
func (s *SafeConn) Close() error {
	s.mu.Lock()
	if !s.closed {
		s.closed = true
		close(s.out)
	}
	s.mu.Unlock()
	return nil
}

// Hub coordinates active WebSocket connections across rooms.
type Hub struct {
	mu      sync.RWMutex
	sockets map[string]map[string]*SafeConn // code -> memberId -> SafeConn
}

func NewHub() *Hub {
	return &Hub{
		sockets: make(map[string]map[string]*SafeConn),
	}
}

func (h *Hub) Attach(code, memberId string, conn *websocket.Conn) *SafeConn {
	sc := NewSafeConn(conn)
	h.mu.Lock()
	room, ok := h.sockets[code]
	if !ok {
		room = make(map[string]*SafeConn)
		h.sockets[code] = room
	}
	prev := room[memberId]
	room[memberId] = sc
	h.mu.Unlock()

	// Close previous connection outside lock so it doesn't stall other parties
	if prev != nil && prev != sc {
		_ = prev.Close()
	}
	return sc
}

// Detach forgets sc if it is still memberId's socket in the room, and reports whether it was.
// False means a newer socket of the same member replaced it (see Attach): the member is still
// connected through that one, and whoever is cleaning up after sc must not say otherwise.
func (h *Hub) Detach(code, memberId string, sc *SafeConn) bool {
	h.mu.Lock()
	defer h.mu.Unlock()

	room, ok := h.sockets[code]
	if !ok {
		return false
	}
	current := room[memberId] == sc
	if current {
		delete(room, memberId)
	}
	if len(room) == 0 {
		delete(h.sockets, code)
	}
	return current
}

func (h *Hub) DropParty(code string) {
	h.mu.Lock()
	room := h.sockets[code]
	delete(h.sockets, code)
	h.mu.Unlock()

	if room != nil {
		for _, sc := range room {
			_ = sc.Close()
		}
	}
}

// EndRoom tells every socket of a room why it is ending (payload, typically a "bye"), then
// closes each with closeCode, and forgets the room.
func (h *Hub) EndRoom(code string, payload interface{}, closeCode int, reason string) {
	frame, err := json.Marshal(payload)
	h.mu.Lock()
	room := h.sockets[code]
	delete(h.sockets, code)
	h.mu.Unlock()
	for _, sc := range room {
		if err == nil {
			_ = sc.WriteBytes(frame)
		}
		sc.CloseWith(closeCode, reason)
	}
}

// CloseMemberWith closes one member's socket with closeCode, after what is already queued for it.
func (h *Hub) CloseMemberWith(code, memberId string, closeCode int, reason string) {
	h.mu.RLock()
	var target *SafeConn
	if room := h.sockets[code]; room != nil {
		target = room[memberId]
	}
	h.mu.RUnlock()
	if target != nil {
		target.CloseWith(closeCode, reason)
	}
}

// All returns every open socket, for a server that is shutting down.
func (h *Hub) All() []*SafeConn {
	h.mu.RLock()
	defer h.mu.RUnlock()
	var out []*SafeConn
	for _, room := range h.sockets {
		for _, sc := range room {
			out = append(out, sc)
		}
	}
	return out
}

func (h *Hub) MembersOnline(code string) []string {
	h.mu.RLock()
	defer h.mu.RUnlock()

	room := h.sockets[code]
	if room == nil {
		return nil
	}
	members := make([]string, 0, len(room))
	for mid := range room {
		members = append(members, mid)
	}
	return members
}

func (h *Hub) ActiveCodes() []string {
	h.mu.RLock()
	defer h.mu.RUnlock()

	codes := make([]string, 0, len(h.sockets))
	for c := range h.sockets {
		codes = append(codes, c)
	}
	return codes
}

func (h *Hub) Send(code, memberId string, payload interface{}) {
	h.mu.RLock()
	room := h.sockets[code]
	var target *SafeConn
	if room != nil {
		target = room[memberId]
	}
	h.mu.RUnlock()

	if target != nil {
		_ = target.WriteJSON(payload)
	}
}

func (h *Hub) CloseMember(code, memberId string) {
	h.mu.RLock()
	room := h.sockets[code]
	var target *SafeConn
	if room != nil { target = room[memberId] }
	h.mu.RUnlock()
	if target != nil { _ = target.Close() }
}

// Broadcast queues payload for every member of the room but skipMemberId. It encodes once and
// never waits on the network, so it is safe to call while holding a party's lock.
func (h *Hub) Broadcast(code string, payload interface{}, skipMemberId string) {
	frame, err := json.Marshal(payload)
	if err != nil {
		return
	}

	h.mu.RLock()
	room := h.sockets[code]
	if len(room) == 0 {
		h.mu.RUnlock()
		return
	}
	targets := make([]*SafeConn, 0, len(room))
	for mid, sc := range room {
		if mid != skipMemberId {
			targets = append(targets, sc)
		}
	}
	h.mu.RUnlock()

	for _, sc := range targets {
		_ = sc.WriteBytes(frame)
	}
}

// Count is how many sockets are open across every room, for a ceiling on what one process holds.
func (h *Hub) Count() int {
	h.mu.RLock()
	defer h.mu.RUnlock()
	n := 0
	for _, room := range h.sockets {
		n += len(room)
	}
	return n
}
