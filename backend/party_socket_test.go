package main

import (
	"bytes"
	"encoding/json"
	"errors"
	"fmt"
	"net/http"
	"net/url"
	"testing"
	"time"

	"github.com/gorilla/websocket"

	"github.com/KabirSinghBhatia/BitChord/backend/hub"
	"github.com/KabirSinghBhatia/BitChord/backend/protocol"
)

func createTestParty(t *testing.T, baseURL, user string) (code, token string) {
	t.Helper()
	b, _ := json.Marshal(map[string]string{"userId": user, "deviceId": "dev-" + user, "displayName": user})
	res, err := http.Post(baseURL+"/api/parties", "application/json", bytes.NewReader(b))
	if err != nil {
		t.Fatalf("create: %v", err)
	}
	defer res.Body.Close()
	var created map[string]interface{}
	_ = json.NewDecoder(res.Body).Decode(&created)
	code, _ = created["code"].(string)
	token, _ = created["token"].(string)
	if code == "" || token == "" {
		t.Fatalf("create answered %d %v", res.StatusCode, created)
	}
	return code, token
}

func dialParty(t *testing.T, baseURL, code, token string) *websocket.Conn {
	t.Helper()
	u, _ := url.Parse(baseURL)
	u.Scheme = "ws"
	u.Path = fmt.Sprintf("/ws/parties/%s", code)
	headers := http.Header{}
	headers.Set("Authorization", "Bearer "+token)
	ws, _, err := websocket.DefaultDialer.Dial(u.String(), headers)
	if err != nil {
		t.Fatalf("dial: %v", err)
	}
	return ws
}

// readUntil reads frames until match accepts one, or fails after a few seconds.
func readUntil(t *testing.T, ws *websocket.Conn, what string, match func(map[string]interface{}) bool) map[string]interface{} {
	t.Helper()
	deadline := time.Now().Add(3 * time.Second)
	for time.Now().Before(deadline) {
		_ = ws.SetReadDeadline(deadline)
		var f map[string]interface{}
		if err := ws.ReadJSON(&f); err != nil {
			t.Fatalf("waiting for %s: %v", what, err)
		}
		if match(f) {
			return f
		}
	}
	t.Fatalf("no %s", what)
	return nil
}

// closeCodeAfter reads until the socket closes and returns its close code.
func closeCodeAfter(t *testing.T, ws *websocket.Conn) (int, []map[string]interface{}) {
	t.Helper()
	var frames []map[string]interface{}
	_ = ws.SetReadDeadline(time.Now().Add(3 * time.Second))
	for {
		var f map[string]interface{}
		err := ws.ReadJSON(&f)
		if err == nil {
			frames = append(frames, f)
			continue
		}
		var ce *websocket.CloseError
		if errors.As(err, &ce) {
			return ce.Code, frames
		}
		t.Fatalf("socket ended without a close frame: %v", err)
	}
}

func hasFrame(frames []map[string]interface{}, kind, field, value string) bool {
	for _, f := range frames {
		if f["type"] == kind && f[field] == value {
			return true
		}
	}
	return false
}

// After a server restart the party is gone. The socket must say so in a way the apps act on
// (an error frame they already handle, then a final close code), not a bare 404 they retry forever.
func TestSocketToUnknownPartyIsRefusedWithReason(t *testing.T) {
	ts := setupTestServer()
	defer ts.Close()

	ws := dialParty(t, ts.URL, "ZZZZZZ", "deadbeef")
	defer ws.Close()
	code, frames := closeCodeAfter(t, ws)
	if code != protocol.ClosePartyEnded {
		t.Fatalf("close code = %d, want %d", code, protocol.ClosePartyEnded)
	}
	if !hasFrame(frames, protocol.FrameError, "error", "no_such_party") {
		t.Fatalf("no no_such_party error frame before the close: %v", frames)
	}
}

func TestSocketWithBadTokenIsRefusedWithReason(t *testing.T) {
	ts := setupTestServer()
	defer ts.Close()
	code, _ := createTestParty(t, ts.URL, "host")

	ws := dialParty(t, ts.URL, code, "not-a-member")
	defer ws.Close()
	closeCode, frames := closeCodeAfter(t, ws)
	if closeCode != protocol.CloseBadToken {
		t.Fatalf("close code = %d, want %d", closeCode, protocol.CloseBadToken)
	}
	if !hasFrame(frames, protocol.FrameError, "error", "bad_token") {
		t.Fatalf("no bad_token error frame before the close: %v", frames)
	}
}

// A control repeated with the same request id (its echo was lost) is not applied twice.
func TestRepeatedRequestIdIsAppliedOnce(t *testing.T) {
	ts := setupTestServer()
	defer ts.Close()
	code, token := createTestParty(t, ts.URL, "host")
	ws := dialParty(t, ts.URL, code, token)
	defer ws.Close()
	readUntil(t, ws, "welcome", func(f map[string]interface{}) bool { return f["type"] == protocol.FrameWelcome })

	add := map[string]interface{}{
		"type":      protocol.FrameControl,
		"action":    protocol.ActionQueueAdd,
		"requestId": "req-1",
		"tracks":    []interface{}{map[string]interface{}{"videoId": "song", "title": "Song"}},
	}
	for i := 0; i < 2; i++ {
		if err := ws.WriteJSON(add); err != nil {
			t.Fatal(err)
		}
	}
	// A third, different id: applied. Its queue frame is the one to read the length from.
	add["requestId"] = "req-2"
	if err := ws.WriteJSON(add); err != nil {
		t.Fatal(err)
	}
	queueLen := func(f map[string]interface{}) int {
		q, _ := f["queue"].(map[string]interface{})
		items, _ := q["items"].([]interface{})
		return len(items)
	}
	var last map[string]interface{}
	readUntil(t, ws, "queue with the second add", func(f map[string]interface{}) bool {
		if f["type"] != protocol.FrameQueue {
			return false
		}
		last = f
		return queueLen(f) >= 2
	})
	if n := queueLen(last); n != 2 {
		t.Fatalf("queue holds %d tracks, want 2 (req-1 once, req-2 once)", n)
	}
}

// A refusal names what it refused and echoes the request id, so a client drops only that control.
func TestRefusalNamesActionAndRequestId(t *testing.T) {
	ts := setupTestServer()
	defer ts.Close()
	code, token := createTestParty(t, ts.URL, "host")
	ws := dialParty(t, ts.URL, code, token)
	defer ws.Close()

	_ = ws.WriteJSON(map[string]interface{}{
		"type": protocol.FrameControl, "action": protocol.ActionQueueRemove,
		"videoId": "nothing-here", "requestId": "rm-1",
	})
	f := readUntil(t, ws, "error", func(f map[string]interface{}) bool { return f["type"] == protocol.FrameError })
	if f["refused"] != protocol.ActionQueueRemove || f["requestId"] != "rm-1" || f["error"] != "not_found" {
		t.Fatalf("refusal = %v", f)
	}
	// Refused, so the same id may be tried again later and is not taken for a repeat.
	_ = ws.WriteJSON(map[string]interface{}{
		"type": protocol.FrameControl, "action": protocol.ActionQueueRemove,
		"videoId": "nothing-here", "requestId": "rm-1",
	})
	readUntil(t, ws, "second error", func(f map[string]interface{}) bool {
		return f["type"] == protocol.FrameError && f["requestId"] == "rm-1"
	})
}

func TestLeaveClosesTheSocket(t *testing.T) {
	ts := setupTestServer()
	defer ts.Close()
	code, token := createTestParty(t, ts.URL, "host")
	ws := dialParty(t, ts.URL, code, token)
	defer ws.Close()
	readUntil(t, ws, "welcome", func(f map[string]interface{}) bool { return f["type"] == protocol.FrameWelcome })

	req, _ := http.NewRequest(http.MethodPost, ts.URL+"/api/parties/"+code+"/leave", nil)
	req.Header.Set("Authorization", "Bearer "+token)
	res, err := http.DefaultClient.Do(req)
	if err != nil || res.StatusCode != http.StatusOK {
		t.Fatalf("leave: %v %v", res, err)
	}
	closeCode, frames := closeCodeAfter(t, ws)
	if closeCode != protocol.CloseRemoved {
		t.Fatalf("close code = %d, want %d", closeCode, protocol.CloseRemoved)
	}
	if !hasFrame(frames, protocol.FrameBye, "reason", "left") {
		t.Fatalf("no bye before the close: %v", frames)
	}
}

func TestEndedPartySaysByeBeforeClosing(t *testing.T) {
	ts := setupTestServer()
	defer ts.Close()
	code, token := createTestParty(t, ts.URL, "host")
	ws := dialParty(t, ts.URL, code, token)
	defer ws.Close()
	readUntil(t, ws, "welcome", func(f map[string]interface{}) bool { return f["type"] == protocol.FrameWelcome })

	heartbeat(1 << 50) // far past every party's maximum age
	closeCode, frames := closeCodeAfter(t, ws)
	if closeCode != protocol.ClosePartyEnded {
		t.Fatalf("close code = %d, want %d", closeCode, protocol.ClosePartyEnded)
	}
	if !hasFrame(frames, protocol.FrameBye, "reason", "ended") {
		t.Fatalf("no bye(ended) before the close: %v", frames)
	}
}

// The server pings, so a peer that vanished is noticed; any WebSocket client answers by itself.
func TestServerPingsSockets(t *testing.T) {
	previous := hub.PingInterval
	hub.PingInterval = 50 * time.Millisecond
	defer func() { hub.PingInterval = previous }()

	ts := setupTestServer()
	defer ts.Close()
	code, token := createTestParty(t, ts.URL, "host")
	ws := dialParty(t, ts.URL, code, token)
	defer ws.Close()

	pinged := make(chan struct{}, 1)
	ws.SetPingHandler(func(string) error {
		select {
		case pinged <- struct{}{}:
		default:
		}
		return nil
	})
	go func() {
		for {
			if _, _, err := ws.ReadMessage(); err != nil {
				return
			}
		}
	}()
	select {
	case <-pinged:
	case <-time.After(2 * time.Second):
		t.Fatalf("no ping from the server")
	}
}

func TestMembersFrameIsOrderedByJoin(t *testing.T) {
	ts := setupTestServer()
	defer ts.Close()
	code, token := createTestParty(t, ts.URL, "host")
	for _, who := range []string{"b", "c", "d"} {
		time.Sleep(3 * time.Millisecond) // distinct join instants; ties are broken by random id
		b, _ := json.Marshal(map[string]string{"userId": who, "deviceId": "dev-" + who, "displayName": who})
		res, err := http.Post(ts.URL+"/api/parties/"+code+"/join", "application/json", bytes.NewReader(b))
		if err != nil || res.StatusCode != http.StatusOK {
			t.Fatalf("join %s: %v %v", who, res, err)
		}
	}
	ws := dialParty(t, ts.URL, code, token)
	defer ws.Close()
	f := readUntil(t, ws, "members", func(f map[string]interface{}) bool { return f["type"] == protocol.FrameMembers })
	members, _ := f["members"].([]interface{})
	var names []string
	for _, m := range members {
		names = append(names, m.(map[string]interface{})["displayName"].(string))
	}
	want := []string{"host", "b", "c", "d"}
	if fmt.Sprint(names) != fmt.Sprint(want) {
		t.Fatalf("members in order %v, want %v", names, want)
	}
}

// An app that reconnects before the server notices its old socket died has two sockets for one
// member for a moment; the new one closes the old. The old one's clean-up must not mark the
// member away: it is connected, through the new socket.
func TestReplacedSocketDoesNotMarkMemberAway(t *testing.T) {
	ts := setupTestServer()
	defer ts.Close()
	code, token := createTestParty(t, ts.URL, "host")
	first := dialParty(t, ts.URL, code, token)
	defer first.Close()
	readUntil(t, first, "welcome", func(f map[string]interface{}) bool { return f["type"] == protocol.FrameWelcome })

	second := dialParty(t, ts.URL, code, token)
	defer second.Close()
	readUntil(t, second, "welcome", func(f map[string]interface{}) bool { return f["type"] == protocol.FrameWelcome })
	// The server closes the first socket once the second is attached.
	_ = first.SetReadDeadline(time.Now().Add(3 * time.Second))
	for {
		if _, _, err := first.ReadMessage(); err != nil {
			break
		}
	}
	time.Sleep(150 * time.Millisecond) // let the first socket's clean-up run

	req, _ := http.NewRequest(http.MethodGet, ts.URL+"/api/parties/"+code, nil)
	req.Header.Set("Authorization", "Bearer "+token)
	res, err := http.DefaultClient.Do(req)
	if err != nil || res.StatusCode != http.StatusOK {
		t.Fatalf("snapshot: %v %v", res, err)
	}
	defer res.Body.Close()
	var snapshot map[string]interface{}
	_ = json.NewDecoder(res.Body).Decode(&snapshot)
	members, _ := snapshot["members"].([]interface{})
	if len(members) != 1 {
		t.Fatalf("members = %v", members)
	}
	if connected, _ := members[0].(map[string]interface{})["connected"].(bool); !connected {
		t.Fatalf("the host is connected through its new socket but shows as away: %v", members[0])
	}
}
