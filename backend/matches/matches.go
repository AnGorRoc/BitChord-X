// Package matches keeps which YouTube Music track an imported song from another
// service turned out to be, so a playlist import anywhere only searches for the
// tracks nobody has matched yet.
//
// The answer to "this title by this artist is that video" does not change between
// imports or between people, so it is shared. Entries are filed under whatever
// key the client chose (the apps use the lower-cased "title|artist|language"),
// the first answer for a key stands, and the oldest entries go when the store is
// full. A file on disk, when a directory is given, carries them across restarts.
package matches

import (
	"container/list"
	"encoding/json"
	"errors"
	"os"
	"path/filepath"
	"regexp"
	"sync"
	"time"
)

const (
	// MaxKeyLen bounds a key; titles and artists are short, a long key is not one.
	MaxKeyLen = 240
	// MaxEntryBytes bounds one stored track.
	MaxEntryBytes = 2048
	fileName      = "matches.json"
)

var videoID = regexp.MustCompile(`^[A-Za-z0-9_-]{11}$`)

// Track is the part of a song worth keeping. Field names are the apps' own.
type Track struct {
	VideoID   string `json:"v"`
	Title     string `json:"t"`
	Artist    string `json:"a"`
	Thumbnail string `json:"i,omitempty"`
	Duration  string `json:"d,omitempty"`
	ArtistID  string `json:"ai,omitempty"`
	AlbumID   string `json:"al,omitempty"`
	AlbumName string `json:"an,omitempty"`
}

// Valid reports whether a track is one that may be stored.
func (t Track) Valid() bool {
	if !videoID.MatchString(t.VideoID) || t.Title == "" || t.Artist == "" {
		return false
	}
	raw, err := json.Marshal(t)
	return err == nil && len(raw) <= MaxEntryBytes
}

// ValidKey reports whether a key may be used.
func ValidKey(key string) bool { return key != "" && len(key) <= MaxKeyLen }

type entry struct {
	key   string
	track Track
}

// Store is a bounded, concurrency-safe set of matches.
type Store struct {
	mu    sync.Mutex
	max   int
	order *list.List // front = newest
	byKey map[string]*list.Element
	path  string
	dirty bool
}

// NewStore makes a store holding at most max entries. With a non-empty dir it
// reads what an earlier run saved there and [Store.Flush] writes it back.
func NewStore(dir string, max int) (*Store, error) {
	s := &Store{max: max, order: list.New(), byKey: map[string]*list.Element{}}
	if dir == "" {
		return s, nil
	}
	if err := os.MkdirAll(dir, 0o755); err != nil {
		return s, err
	}
	s.path = filepath.Join(dir, fileName)
	raw, err := os.ReadFile(s.path)
	if errors.Is(err, os.ErrNotExist) {
		return s, nil
	}
	if err != nil {
		return s, err
	}
	var saved []struct {
		Key   string `json:"k"`
		Track Track  `json:"s"`
	}
	if err := json.Unmarshal(raw, &saved); err != nil {
		return s, err
	}
	// Saved newest first; pushing to the back keeps that order.
	for _, e := range saved {
		if ValidKey(e.Key) && e.Track.Valid() {
			s.byKey[e.Key] = s.order.PushBack(&entry{e.Key, e.Track})
		}
	}
	s.trim()
	return s, nil
}

// Get returns the stored track for key.
func (s *Store) Get(key string) (Track, bool) {
	s.mu.Lock()
	defer s.mu.Unlock()
	el, ok := s.byKey[key]
	if !ok {
		return Track{}, false
	}
	return el.Value.(*entry).track, true
}

// Put files a track under key unless one is already there, and says whether it
// was stored. The first answer stands: a later, different one does not replace it.
func (s *Store) Put(key string, t Track) bool {
	if !ValidKey(key) || !t.Valid() {
		return false
	}
	s.mu.Lock()
	defer s.mu.Unlock()
	if _, ok := s.byKey[key]; ok {
		return false
	}
	s.byKey[key] = s.order.PushFront(&entry{key, t})
	s.dirty = true
	s.trim()
	return true
}

// Len is how many matches are held.
func (s *Store) Len() int {
	s.mu.Lock()
	defer s.mu.Unlock()
	return s.order.Len()
}

// Flush writes the store to disk if it changed since the last write.
func (s *Store) Flush() error {
	s.mu.Lock()
	if s.path == "" || !s.dirty {
		s.mu.Unlock()
		return nil
	}
	saved := make([]struct {
		Key   string `json:"k"`
		Track Track  `json:"s"`
	}, 0, s.order.Len())
	for el := s.order.Front(); el != nil; el = el.Next() {
		e := el.Value.(*entry)
		saved = append(saved, struct {
			Key   string `json:"k"`
			Track Track  `json:"s"`
		}{e.key, e.track})
	}
	s.dirty = false
	path := s.path
	s.mu.Unlock()

	raw, err := json.Marshal(saved)
	if err != nil {
		return err
	}
	tmp := path + ".tmp"
	if err := os.WriteFile(tmp, raw, 0o644); err != nil {
		return err
	}
	return os.Rename(tmp, path)
}

// RunFlusher writes the store every interval until stop is closed.
func (s *Store) RunFlusher(interval time.Duration, stop <-chan struct{}) {
	t := time.NewTicker(interval)
	defer t.Stop()
	for {
		select {
		case <-t.C:
			_ = s.Flush()
		case <-stop:
			_ = s.Flush()
			return
		}
	}
}

func (s *Store) trim() {
	for s.max > 0 && s.order.Len() > s.max {
		last := s.order.Back()
		delete(s.byKey, last.Value.(*entry).key)
		s.order.Remove(last)
		s.dirty = true
	}
}
