package protocol

import (
	"errors"
	"net/url"
	"regexp"
	"strings"
	"unicode"
)

// Server -> Client frame types
const (
	FrameWelcome = "welcome"
	FrameState   = "state"
	FrameQueue   = "queue"
	FrameMembers = "members"
	FramePong    = "pong"
	FrameError   = "error"
	FrameBye     = "bye"
	FrameActivity = "activity"
)

// WebSocket close codes the server ends a party socket with (4000-4999 is the range RFC 6455
// leaves to applications). An ending with one of these is final: reconnecting with the same
// token cannot succeed, so a client stops its reconnect loop. Anything else (1001 going away
// on a restart, 1006 a dropped network) is a drop to heal by reconnecting.
const (
	CloseBadToken   = 4401 // the token belongs to no member of this party
	CloseRemoved    = 4403 // the host removed this member, or it left
	ClosePartyEnded = 4404 // no party with this code, or it just ended
)

// Client -> Server frame types
const (
	FramePing      = "ping"
	FrameControl   = "control"
	FrameSync      = "sync"
	FrameSyncQueue = "syncQueue"
	FrameReport    = "report"
)

// Control actions
const (
	ActionPlay        = "play"
	ActionPause       = "pause"
	ActionSeek        = "seek"
	ActionSetTrack    = "setTrack"
	ActionSetQueue    = "setQueue"
	ActionQueueAdd    = "queueAdd"
	ActionQueueRemove = "queueRemove"
	ActionQueueClear  = "queueClear"
	ActionQueueMove   = "queueMove"
	ActionNext        = "next"
	ActionPrevious    = "previous"
	ActionKick        = "kick"
	ActionSetMaxMembers = "setMaxMembers"
	ActionSetAutoplay = "setAutoplay"
	ActionSetHostOnlyControl = "setHostOnlyControl"
	// ActionSetListening is a member choosing whether sound comes out of their
	// own device. It is about the sender only, so it is neither host-only nor
	// held back by hostOnlyControl.
	ActionSetListening = "setListening"
)

// ControlActions are the actions a party's HostOnlyControl setting restricts to
// the host. Membership actions are not here: kick and setMaxMembers are already
// host-only unconditionally, and setHostOnlyControl has to stay reachable by
// the host to be turned back off.
var ControlActions = map[string]bool{
	ActionPlay:        true,
	ActionPause:       true,
	ActionSeek:        true,
	ActionSetTrack:    true,
	ActionSetQueue:    true,
	ActionQueueAdd:    true,
	ActionQueueRemove: true,
	ActionQueueClear:  true,
	ActionQueueMove:   true,
	ActionNext:        true,
	ActionPrevious:    true,
	ActionSetAutoplay: true,
}

// JoinRequest is the identity submitted when creating or joining a party.
type JoinRequest struct {
	UserId      string  `json:"userId"`
	DeviceId    string  `json:"deviceId"`
	DisplayName string  `json:"displayName"`
	AvatarUrl   *string `json:"avatarUrl,omitempty"`
	MaxMembers  *int    `json:"maxMembers,omitempty"`
	AutoplayEnabled *bool `json:"autoplayEnabled,omitempty"`
	// AccountProof is a hash only the person's own devices can produce (64 hex characters). Devices
	// presenting the same one are the same person in the party. A malformed one is ignored, which
	// leaves the device a person of its own, exactly as before this field existed.
	AccountProof string `json:"accountProof,omitempty"`
	// DeviceName is what the person calls this device ("Pixel", "IOP"); shown under their name.
	DeviceName string `json:"deviceName,omitempty"`
}

var accountProofPattern = regexp.MustCompile(`^[0-9a-f]{64}$`)

// sanitizeText removes ASCII/Unicode control characters and directional overrides
// so user-supplied strings cannot spoof UI layout or corrupt logs.
func sanitizeText(s string) string {
	var b strings.Builder
	b.Grow(len(s))
	for _, r := range s {
		if unicode.IsControl(r) || (r >= 0x202A && r <= 0x202E) || (r >= 0x2066 && r <= 0x2069) {
			continue
		}
		b.WriteRune(r)
	}
	return strings.TrimSpace(b.String())
}

// Validate ensures all required identity fields are present and safe.
func (r *JoinRequest) Validate() error {
	r.UserId = sanitizeText(r.UserId)
	if r.UserId == "" || len(r.UserId) > 128 {
		return errors.New("userId must be between 1 and 128 characters")
	}

	r.DeviceId = sanitizeText(r.DeviceId)
	if r.DeviceId == "" || len(r.DeviceId) > 128 {
		return errors.New("deviceId must be between 1 and 128 characters")
	}

	r.DisplayName = sanitizeText(r.DisplayName)
	if r.DisplayName == "" || len(r.DisplayName) > 80 {
		return errors.New("displayName must be between 1 and 80 characters")
	}

	if r.AvatarUrl != nil {
		trimmed := sanitizeText(*r.AvatarUrl)
		if trimmed == "" {
			r.AvatarUrl = nil
		} else if len(trimmed) > 1000 {
			return errors.New("avatarUrl must not exceed 1000 characters")
		} else {
			u, err := url.Parse(trimmed)
			if err != nil || (u.Scheme != "http" && u.Scheme != "https") || u.Host == "" {
				return errors.New("avatarUrl must be an http(s) URL")
			}
			r.AvatarUrl = &trimmed
		}
	}
	if !accountProofPattern.MatchString(r.AccountProof) {
		r.AccountProof = ""
	}
	r.DeviceName = sanitizeText(r.DeviceName)
	if len(r.DeviceName) > 60 {
		runes := []rune(r.DeviceName)
		if len(runes) > 60 {
			r.DeviceName = string(runes[:60])
		}
	}
	if r.MaxMembers != nil && (*r.MaxMembers < 2 || *r.MaxMembers > 10) {
		return errors.New("maxMembers must be between 2 and 10")
	}
	return nil
}
