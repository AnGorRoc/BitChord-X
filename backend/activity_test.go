package main

import (
	"strings"
	"testing"

	"github.com/KabirSinghBhatia/BitChord/backend/party"
	"github.com/KabirSinghBhatia/BitChord/backend/protocol"
)

// The activity line repeats a title the sender wrote to everybody in the party; it is cleaned the
// way a queued track's title is, so no control or direction-override character, and no essay,
// reaches anyone's screen through it.
func TestActivityCleansTheSendersTitle(t *testing.T) {
	m := &party.Member{DisplayName: "Ana"}
	title := "Song‮gnos\n" + strings.Repeat("x", 500)
	f := activityFrame(m, protocol.ActionQueueAdd, map[string]interface{}{
		"track": map[string]interface{}{"videoId": "v", "title": title},
	})
	detail, _ := f["detail"].(string)
	if strings.ContainsAny(detail, "‮\n") {
		t.Fatalf("control characters reached the activity line: %q", detail)
	}
	if len([]rune(detail)) > 160 {
		t.Fatalf("the activity line is %d runes long", len([]rune(detail)))
	}
}

func TestActivityNamesTheRuleThatChanged(t *testing.T) {
	m := &party.Member{DisplayName: "Ana"}
	for _, c := range []struct {
		action  string
		enabled bool
		want    string
	}{
		{protocol.ActionSetHostOnlyControl, true, "Made the host the only one who controls the music"},
		{protocol.ActionSetHostOnlyControl, false, "Let everyone control the music"},
		{protocol.ActionSetAutoplay, true, "Turned AutoPlay on"},
		{protocol.ActionSetAutoplay, false, "Turned AutoPlay off"},
	} {
		f := activityFrame(m, c.action, map[string]interface{}{"enabled": c.enabled})
		if f["detail"] != c.want {
			t.Errorf("%s(%v): %q, want %q", c.action, c.enabled, f["detail"], c.want)
		}
	}
}
