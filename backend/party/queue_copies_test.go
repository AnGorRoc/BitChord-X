package party

import "testing"

func ids(q []*Track) []string {
	out := make([]string, len(q))
	for i, t := range q {
		out[i] = t.VideoId
	}
	return out
}

func sameIds(t *testing.T, got []*Track, want ...string) {
	t.Helper()
	g := ids(got)
	if len(g) != len(want) {
		t.Fatalf("queue = %v, want %v", g, want)
	}
	for i := range want {
		if g[i] != want[i] {
			t.Fatalf("queue = %v, want %v", g, want)
		}
	}
}

// A song that already played and is queued again: removing it must take the copy still to come,
// not the one in history (which used to be found first and then refused or removed).
func TestRemoveUpcomingSkipsHistoryCopy(t *testing.T) {
	ps := NewPlaybackState()
	a, b, cur, a2 := &Track{VideoId: "a"}, &Track{VideoId: "b"}, &Track{VideoId: "cur"}, &Track{VideoId: "a"}
	ps.SetTrack(nil, cur, 0, true, nil, nil)
	ps.SetQueue(nil, []*Track{a, b, cur, a2}, 2)

	if !ps.RemoveUpcoming(nil, "a", -1) {
		t.Fatalf("remove of the waiting copy refused")
	}
	sameIds(t, ps.Queue, "a", "b", "cur")
	if ps.QueueIndex != 2 {
		t.Fatalf("QueueIndex = %d, want 2", ps.QueueIndex)
	}
	if ps.RemoveUpcoming(nil, "a", -1) {
		t.Fatalf("a song only in history is not upcoming and must not be removed")
	}
}

// Two copies waiting: the index the sender pointed at picks which one goes.
func TestRemoveUpcomingHonoursIndexHint(t *testing.T) {
	ps := NewPlaybackState()
	cur := &Track{VideoId: "cur"}
	x1 := &Track{VideoId: "x", Title: "first"}
	mid := &Track{VideoId: "m"}
	x2 := &Track{VideoId: "x", Title: "second"}
	ps.SetTrack(nil, cur, 0, true, nil, nil)
	ps.SetQueue(nil, []*Track{cur, x1, mid, x2}, 0)

	if !ps.RemoveUpcoming(nil, "x", 3) {
		t.Fatalf("remove refused")
	}
	if len(ps.Queue) != 3 || ps.Queue[1].Title != "first" {
		t.Fatalf("the hinted (second) copy should have gone, queue = %v", ids(ps.Queue))
	}
	// A stale hint that no longer names the track falls back to the first waiting copy.
	if !ps.RemoveUpcoming(nil, "x", 2) {
		t.Fatalf("remove with stale hint refused")
	}
	sameIds(t, ps.Queue, "cur", "m")
}

func TestMoveUpcomingByVideoIdSkipsHistoryCopy(t *testing.T) {
	ps := NewPlaybackState()
	a, cur, b, a2 := &Track{VideoId: "a"}, &Track{VideoId: "cur"}, &Track{VideoId: "b"}, &Track{VideoId: "a"}
	ps.SetTrack(nil, cur, 0, true, nil, nil)
	ps.SetQueue(nil, []*Track{a, cur, b, a2}, 1)

	if !ps.MoveUpcoming(nil, 3, 2, "a") {
		t.Fatalf("move of the waiting copy refused")
	}
	sameIds(t, ps.Queue, "a", "cur", "a", "b")
}
