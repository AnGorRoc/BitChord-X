package main

import (
	"encoding/json"
	"net/http"
	"sort"

	"github.com/KabirSinghBhatia/BitChord/backend/clock"
	"github.com/KabirSinghBhatia/BitChord/backend/party"
)

// partySummary is what the admin dashboard shows of one live party: its shape and health, never
// who is in it or what it plays. The code is cut to its first two characters, enough to tell two
// parties apart in the list and not enough to join one.
type partySummary struct {
	Code            string `json:"code"`
	AgeMs           int64  `json:"ageMs"`
	IdleMs          int64  `json:"idleMs"`
	People          int    `json:"people"`
	Devices         int    `json:"devices"`
	Connected       int    `json:"connected"`
	Silent          int    `json:"silent"`
	MaxMembers      int    `json:"maxMembers"`
	State           string `json:"state"` // playing, paused or idle (nothing loaded)
	Upcoming        int    `json:"upcoming"`
	History         int    `json:"history"`
	HostOnlyControl bool   `json:"hostOnlyControl"`
	Autoplay        bool   `json:"autoplay"`
	EmptyForMs      int64  `json:"emptyForMs,omitempty"`
}

func summariseParty(p *party.Party, now int64) partySummary {
	p.Lock()
	defer p.Unlock()
	s := partySummary{
		Code:            maskCode(p.Code),
		AgeMs:           now - p.CreatedAtMs,
		IdleMs:          now - p.TouchedAtMs,
		People:          p.PersonCount(),
		Devices:         len(p.Members),
		MaxMembers:      p.MaxMembers,
		HostOnlyControl: p.HostOnlyControl,
		State:           "idle",
	}
	for _, m := range p.Members {
		if m.Connected {
			s.Connected++
		}
		if m.Silent {
			s.Silent++
		}
	}
	if pb := p.Playback; pb != nil {
		s.Autoplay = pb.AutoplayEnabled
		if pb.Track != nil {
			s.State = "paused"
			if pb.IsPlaying {
				s.State = "playing"
			}
		}
		if pb.QueueIndex >= 0 {
			s.History = pb.QueueIndex
			s.Upcoming = len(pb.Queue) - pb.QueueIndex - 1
		} else {
			s.Upcoming = len(pb.Queue)
		}
		if s.Upcoming < 0 {
			s.Upcoming = 0
		}
	}
	if p.EmptySinceMs != nil {
		s.EmptyForMs = now - *p.EmptySinceMs
	}
	return s
}

func maskCode(code string) string {
	runes := []rune(code)
	if len(runes) <= 2 {
		return code
	}
	out := string(runes[:2])
	for range runes[2:] {
		out += "•"
	}
	return out
}

// partySummaries lists every live party, the busiest first.
func partySummaries() []partySummary {
	now := clock.NowMs()
	parties := store.All()
	out := make([]partySummary, 0, len(parties))
	for _, p := range parties {
		out = append(out, summariseParty(p, now))
	}
	sort.Slice(out, func(i, j int) bool {
		if out[i].Connected != out[j].Connected {
			return out[i].Connected > out[j].Connected
		}
		return out[i].AgeMs < out[j].AgeMs
	})
	return out
}

// registerAdminParties adds the party list to the private admin port.
func registerAdminParties(mux *http.ServeMux) {
	mux.HandleFunc("GET /api/admin/parties/list", func(w http.ResponseWriter, r *http.Request) {
		w.Header().Set("Content-Type", "application/json; charset=utf-8")
		w.Header().Set("Cache-Control", "no-store")
		_ = json.NewEncoder(w).Encode(map[string]interface{}{
			"parties":  partySummaries(),
			"serverMs": clock.NowMs(),
		})
	})
}
