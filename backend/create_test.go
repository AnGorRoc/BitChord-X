package main

import (
	"bytes"
	"encoding/json"
	"net/http"
	"testing"

	"github.com/KabirSinghBhatia/BitChord/backend/config"
)

// A party whose creator did not choose a size gets JAM_MAX_MEMBERS, not a fixed five.
func TestNewPartySizeFollowsTheServerSetting(t *testing.T) {
	previous := config.MaxMembers
	config.MaxMembers = 7
	defer func() { config.MaxMembers = previous }()

	ts := setupTestServer()
	defer ts.Close()
	b, _ := json.Marshal(map[string]string{"userId": "u", "deviceId": "d", "displayName": "U"})
	res, err := http.Post(ts.URL+"/api/parties", "application/json", bytes.NewReader(b))
	if err != nil {
		t.Fatalf("create: %v", err)
	}
	defer res.Body.Close()
	var created struct {
		Party struct {
			MaxMembers int `json:"maxMembers"`
		} `json:"party"`
	}
	_ = json.NewDecoder(res.Body).Decode(&created)
	if created.Party.MaxMembers != 7 {
		t.Fatalf("maxMembers = %d, want 7", created.Party.MaxMembers)
	}
}
