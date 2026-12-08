package party

import (
	"fmt"
	"testing"
)

// A long party keeps a bounded history: the tracks it played are dropped from the front once
// there are too many, the current track and everything still to come are kept, and the index
// still names the current track.
func TestQueueHistoryIsBounded(t *testing.T) {
	pb := NewPlaybackState()
	who := "m"
	add := func(n int, prefix string) {
		for i := 0; i < n; i++ {
			pb.AddUpcoming(&who, []*Track{{VideoId: fmt.Sprintf("%s%d", prefix, i)}}, false)
		}
	}
	add(5, "seed")
	pb.Step(&who, 1, nil) // the first track plays

	// Play far past the bound, one song at a time, with a song queued after each.
	for i := 0; i < MaxQueueHistory+historySlack+100; i++ {
		if !pb.Step(&who, 1, nil) {
			t.Fatalf("step %d failed", i)
		}
		add(1, fmt.Sprintf("more%d-", i))
	}

	history := pb.QueueIndex
	if history > MaxQueueHistory+historySlack {
		t.Fatalf("%d played tracks kept, want at most %d", history, MaxQueueHistory+historySlack)
	}
	if history < MaxQueueHistory {
		t.Fatalf("only %d played tracks kept, want at least %d", history, MaxQueueHistory)
	}
	if pb.Track == nil || pb.Queue[pb.QueueIndex].VideoId != pb.Track.VideoId {
		t.Fatalf("index %d no longer names the current track", pb.QueueIndex)
	}
	if upcoming := len(pb.Queue) - pb.QueueIndex - 1; upcoming != 4 {
		t.Fatalf("%d tracks to come, want 4: trimming must not touch them", upcoming)
	}
}

// Short parties are never trimmed: indices only move once the history is well past the bound.
func TestShortHistoryIsUntouched(t *testing.T) {
	pb := NewPlaybackState()
	who := "m"
	for i := 0; i < 30; i++ {
		pb.AddUpcoming(&who, []*Track{{VideoId: fmt.Sprintf("t%d", i)}}, false)
	}
	for i := 0; i < 20; i++ {
		pb.Step(&who, 1, nil)
	}
	pb.AddUpcoming(&who, []*Track{{VideoId: "late"}}, false)
	if len(pb.Queue) != 31 || pb.Queue[0].VideoId != "t0" {
		t.Fatalf("a short history was trimmed: %d tracks, first %s", len(pb.Queue), pb.Queue[0].VideoId)
	}
}
