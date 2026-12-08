package main

import (
	"encoding/json"
	"errors"
	"io"
	"log"
	"net/http"
	"time"

	"github.com/KabirSinghBhatia/BitChord/backend/config"
	"github.com/KabirSinghBhatia/BitChord/backend/matches"
)

// matchesBodyMax is the largest batch body accepted: a few hundred short tracks.
const matchesBodyMax = 160 * 1024

// matchesBatchMax is how many keys or entries one request may carry.
const matchesBatchMax = 200

var (
	matchStore   *matches.Store
	matchLimiter = newIPRateLimiter(time.Minute, config.MatchesRatePerMinute, config.RateLimitMaxEntries)
)

func initMatches() {
	var err error
	matchStore, err = matches.NewStore(config.MatchesDir, config.MatchesMaxEntries)
	if err != nil {
		log.Printf("matches: starting empty (%v)", err)
	}
}

func decodeMatchesBody(w http.ResponseWriter, r *http.Request, dst interface{}) bool {
	r.Body = http.MaxBytesReader(w, r.Body, matchesBodyMax)
	defer r.Body.Close()
	decoder := json.NewDecoder(r.Body)
	if err := decoder.Decode(dst); err != nil {
		var maxErr *http.MaxBytesError
		if errors.As(err, &maxErr) {
			jsonError(w, http.StatusRequestEntityTooLarge, "request_too_large", "Request body is too large.")
		} else {
			jsonError(w, http.StatusUnprocessableEntity, "invalid_json", "Malformed JSON body.")
		}
		return false
	}
	if err := decoder.Decode(&struct{}{}); err != io.EOF {
		jsonError(w, http.StatusUnprocessableEntity, "invalid_json", "Request body must contain one JSON object.")
		return false
	}
	return true
}

// handleMatchesLookup answers which of the asked keys are already matched.
func handleMatchesLookup(w http.ResponseWriter, r *http.Request) {
	if !matchLimiter.Allow(clientIP(r)) {
		jsonError(w, http.StatusTooManyRequests, "rate_limited", "Too many requests from this address.")
		return
	}
	var body struct {
		Keys []string `json:"keys"`
	}
	if !decodeMatchesBody(w, r, &body) {
		return
	}
	if len(body.Keys) > matchesBatchMax {
		jsonError(w, http.StatusUnprocessableEntity, "too_many_keys", "Ask for at most 200 keys at a time.")
		return
	}
	found := map[string]matches.Track{}
	for _, key := range body.Keys {
		if track, ok := matchStore.Get(key); ok {
			found[key] = track
		}
	}
	jsonResponse(w, http.StatusOK, map[string]interface{}{"matches": found})
}

// handleMatchesStore files the matches a client resolved itself. A key already
// answered keeps its answer.
func handleMatchesStore(w http.ResponseWriter, r *http.Request) {
	if !matchLimiter.Allow(clientIP(r)) {
		jsonError(w, http.StatusTooManyRequests, "rate_limited", "Too many requests from this address.")
		return
	}
	var body struct {
		Entries map[string]matches.Track `json:"entries"`
	}
	if !decodeMatchesBody(w, r, &body) {
		return
	}
	if len(body.Entries) > matchesBatchMax {
		jsonError(w, http.StatusUnprocessableEntity, "too_many_entries", "Send at most 200 entries at a time.")
		return
	}
	stored := 0
	for key, track := range body.Entries {
		if matchStore.Put(key, track) {
			stored++
		}
	}
	jsonResponse(w, http.StatusOK, map[string]interface{}{"stored": stored})
}
