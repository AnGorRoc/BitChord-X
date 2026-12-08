package main

import (
	"encoding/json"
	"net/http"
	"net/http/httptest"
	"strings"
	"testing"

	"github.com/KabirSinghBhatia/BitChord/backend/matches"
)

func TestMatchesStoreThenLookup(t *testing.T) {
	matchStore, _ = matches.NewStore("", 100)
	post := func(path, body string, h http.HandlerFunc) *httptest.ResponseRecorder {
		rec := httptest.NewRecorder()
		h(rec, httptest.NewRequest("POST", path, strings.NewReader(body)))
		return rec
	}
	rec := post("/api/matches", `{"entries":{"creep|radiohead|":{"v":"XFkzRNyygfk","t":"Creep","a":"Radiohead"},"bad":{"v":"x","t":"t","a":"a"}}}`, handleMatchesStore)
	if rec.Code != 200 || !strings.Contains(rec.Body.String(), `"stored":1`) {
		t.Fatalf("store: %d %s", rec.Code, rec.Body)
	}
	rec = post("/api/matches/lookup", `{"keys":["creep|radiohead|","nope"]}`, handleMatchesLookup)
	var out struct {
		Matches map[string]matches.Track `json:"matches"`
	}
	if err := json.Unmarshal(rec.Body.Bytes(), &out); err != nil || len(out.Matches) != 1 || out.Matches["creep|radiohead|"].VideoID != "XFkzRNyygfk" {
		t.Fatalf("lookup: %d %s", rec.Code, rec.Body)
	}
}

func TestMatchesRefusesHugeBatch(t *testing.T) {
	matchStore, _ = matches.NewStore("", 100)
	keys := make([]string, 201)
	for i := range keys {
		keys[i] = "k"
	}
	raw, _ := json.Marshal(map[string]interface{}{"keys": keys})
	rec := httptest.NewRecorder()
	handleMatchesLookup(rec, httptest.NewRequest("POST", "/api/matches/lookup", strings.NewReader(string(raw))))
	if rec.Code != http.StatusUnprocessableEntity {
		t.Fatalf("code %d", rec.Code)
	}
}
