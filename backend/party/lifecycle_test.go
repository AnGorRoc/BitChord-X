package party

import "testing"

func TestSeenRequest(t *testing.T) {
	m := &Member{}
	if m.SeenRequest("") || m.SeenRequest("") {
		t.Fatalf("an empty id is never a repeat")
	}
	if m.SeenRequest("r1") {
		t.Fatalf("first sight is not a repeat")
	}
	if !m.SeenRequest("r1") {
		t.Fatalf("second sight is a repeat")
	}
	m.ForgetRequest("r1")
	if m.SeenRequest("r1") {
		t.Fatalf("a forgotten (refused) id may be tried again")
	}
	for i := 0; i < recentRequestWindow+5; i++ {
		m.SeenRequest(string(rune('A' + i%26)) + string(rune('0'+i/26)))
	}
	if len(m.recentRequests) > recentRequestWindow {
		t.Fatalf("window grew to %d", len(m.recentRequests))
	}
}

func TestMembersWireIsOrderedByJoin(t *testing.T) {
	p := NewParty("ABCDEF")
	p.Lock()
	defer p.Unlock()
	for _, id := range []string{"z", "y", "x", "w"} {
		if _, err := p.Join("u-"+id, "d-"+id, id, nil, ""); err != nil {
			t.Fatal(err)
		}
	}
	for i, m := range p.Members {
		m.JoinedAtMs = 100
		_ = i
	}
	first := p.MembersWire()
	for i := 0; i < 20; i++ {
		again := p.MembersWire()
		for j := range first {
			if first[j]["memberId"] != again[j]["memberId"] {
				t.Fatalf("member order changed between two reads of an unchanged party")
			}
		}
	}
}

func TestSweepReportsEndedParties(t *testing.T) {
	s := NewPartyStore()
	p, err := s.Create()
	if err != nil {
		t.Fatal(err)
	}
	empty := int64(0)
	p.EmptySinceMs = &empty
	_, ended := s.SweepAll(1 << 50)
	if len(ended) != 1 || ended[0] != p.Code {
		t.Fatalf("ended = %v, want [%s]", ended, p.Code)
	}
	if s.Len() != 0 {
		t.Fatalf("party not dropped")
	}
}
