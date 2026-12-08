package main

import (
	"testing"

	"github.com/KabirSinghBhatia/BitChord/backend/clock"
	"github.com/KabirSinghBhatia/BitChord/backend/party"
)

// The admin list says how a party is doing without saying who is in it, what it plays, or
// enough of its code to join it.
func TestPartySummaryShowsShapeNotPeople(t *testing.T) {
	p := party.NewPartyWithMaxMembers("ABC234", 6)
	p.Lock()
	host, _ := p.Join("u1", "d1", "Ana", nil, "")
	guest, _ := p.Join("u2", "d2", "Luis", nil, "")
	p.MarkConnected(host, true)
	guest.Silent = true
	who := host.MemberId
	p.Playback.AddUpcoming(&who, []*party.Track{{VideoId: "a", Title: "Secret song"}, {VideoId: "b"}, {VideoId: "c"}}, false)
	p.Playback.Step(&who, 1, nil)
	p.HostOnlyControl = true
	p.Unlock()

	s := summariseParty(p, clock.NowMs())
	if s.Code != "AB••••" {
		t.Errorf("code %q, want it cut to two characters", s.Code)
	}
	if s.People != 2 || s.Devices != 2 || s.Connected != 1 || s.Silent != 1 || s.MaxMembers != 6 {
		t.Errorf("counts %+v", s)
	}
	if s.State != "playing" || s.Upcoming != 2 || s.History != 0 || !s.HostOnlyControl {
		t.Errorf("playback %+v", s)
	}
}
