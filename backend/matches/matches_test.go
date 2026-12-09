package matches

import (
	"strings"
	"testing"
)

func track(id string) Track { return Track{VideoID: id, Title: "Creep", Artist: "Radiohead"} }

func TestFirstAnswerStands(t *testing.T) {
	s, _ := NewStore("", 10)
	if !s.Put("creep|radiohead|", track("XFkzRNyygfk")) {
		t.Fatal("first put refused")
	}
	if s.Put("creep|radiohead|", track("aaaaaaaaaaa")) {
		t.Fatal("second answer replaced the first")
	}
	got, ok := s.Get("creep|radiohead|")
	if !ok || got.VideoID != "XFkzRNyygfk" {
		t.Fatalf("got %+v %v", got, ok)
	}
}

func TestRejectsBadInput(t *testing.T) {
	s, _ := NewStore("", 10)
	cases := map[string]Track{
		"k":                      {VideoID: "short", Title: "t", Artist: "a"},
		"k2":                     {VideoID: "XFkzRNyygfk", Title: "", Artist: "a"},
		"k3":                     {VideoID: "XFkzRNyygfk", Title: strings.Repeat("x", MaxEntryBytes), Artist: "a"},
		strings.Repeat("k", 300): track("XFkzRNyygfk"),
		"":                       track("XFkzRNyygfk"),
	}
	for key, tr := range cases {
		if s.Put(key, tr) {
			t.Errorf("accepted %q", key[:min(len(key), 12)])
		}
	}
}

func TestOldestGoesWhenFull(t *testing.T) {
	s, _ := NewStore("", 2)
	s.Put("a", track("aaaaaaaaaaa"))
	s.Put("b", track("bbbbbbbbbbb"))
	s.Put("c", track("ccccccccccc"))
	if _, ok := s.Get("a"); ok {
		t.Fatal("oldest kept")
	}
	if s.Len() != 2 {
		t.Fatalf("len %d", s.Len())
	}
}

func TestSurvivesRestart(t *testing.T) {
	dir := t.TempDir()
	s, err := NewStore(dir, 10)
	if err != nil {
		t.Fatal(err)
	}
	s.Put("a", track("aaaaaaaaaaa"))
	s.Put("b", track("bbbbbbbbbbb"))
	if err := s.Flush(); err != nil {
		t.Fatal(err)
	}
	again, err := NewStore(dir, 10)
	if err != nil {
		t.Fatal(err)
	}
	if got, ok := again.Get("b"); !ok || got.VideoID != "bbbbbbbbbbb" || again.Len() != 2 {
		t.Fatalf("after restart: %+v %v len %d", got, ok, again.Len())
	}
}
