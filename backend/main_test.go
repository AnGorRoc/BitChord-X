package main

import (
	"bytes"
	"encoding/json"
	"fmt"
	"net/http"
	"net/http/httptest"
	"net/url"
	"strings"
	"testing"
	"time"

	"github.com/gorilla/websocket"

	"github.com/KabirSinghBhatia/BitChord/backend/clock"
	"github.com/KabirSinghBhatia/BitChord/backend/config"
	"github.com/KabirSinghBhatia/BitChord/backend/presence"
	"github.com/KabirSinghBhatia/BitChord/backend/protocol"
)

func setupTestServer() *httptest.Server {
	// Each test server starts with its own party-creation allowance.
	createLimiter = newIPRateLimiter(time.Minute, config.CreateRatePerMinute, config.RateLimitMaxEntries)
	// Every test calls from 127.0.0.1; one test's unknown codes must not use up the next one's.
	failedLookupLimiter = newIPRateLimiter(time.Minute, 10, config.RateLimitMaxEntries)
	joinLimiter = newIPRateLimiter(time.Minute, config.JoinRatePerMinute, config.RateLimitMaxEntries)
	previewLimiter = newIPRateLimiter(time.Minute, config.PreviewRatePerMinute, config.RateLimitMaxEntries)
	mux := http.NewServeMux()
	mux.HandleFunc("GET /{$}", handleRoot)
	mux.HandleFunc("GET /healthz", handleHealthz)
	mux.HandleFunc("GET /api/time", handleTime)
	mux.HandleFunc("GET /api/info", handleInfo)
	mux.HandleFunc("GET /.well-known/assetlinks.json", handleAssetLinks)
	mux.HandleFunc("POST /api/parties", handleCreateParty)
	mux.HandleFunc("POST /api/parties/{code}/join", handleJoinParty)
	mux.HandleFunc("GET /api/parties/{code}", handleGetParty)
	mux.HandleFunc("POST /api/parties/{code}/leave", handleLeaveParty)
	mux.HandleFunc("POST /api/presence", handlePresence)
	mux.HandleFunc("GET /api/stats/live", handleLiveStats)
	mux.HandleFunc("GET /api/stats/live/badge.svg", handleLiveBadge)
	mux.HandleFunc("GET /invite/{code}", handleInviteLanding)
	mux.HandleFunc("GET /logo.png", handleInviteLogo)
	mux.HandleFunc("GET /ws/parties/{code}", handleWebSocket)

	return httptest.NewServer(corsMiddleware(mux))
}

func TestRESTEndpoints(t *testing.T) {
	ts := setupTestServer()
	defer ts.Close()

	// 1. Health check
	res, err := http.Get(ts.URL + "/healthz")
	if err != nil || res.StatusCode != http.StatusOK {
		t.Fatalf("GET /healthz failed: status %v, err %v", res.StatusCode, err)
	}
	var health map[string]interface{}
	_ = json.NewDecoder(res.Body).Decode(&health)
	if health["ok"] != true {
		t.Fatalf("Expected ok: true in healthz")
	}

	// 1b. Non-existent subpaths must return 404, not root 200
	resBogusHealth, err := http.Get(ts.URL + "/1324/healthz")
	if err != nil || resBogusHealth.StatusCode != http.StatusNotFound {
		t.Fatalf("Expected 404 for /1324/healthz, got %v, err %v", resBogusHealth.StatusCode, err)
	}
	resBogusPath, err := http.Get(ts.URL + "/1324")
	if err != nil || resBogusPath.StatusCode != http.StatusNotFound {
		t.Fatalf("Expected 404 for /1324, got %v, err %v", resBogusPath.StatusCode, err)
	}

	// 2. Server time
	resTime, err := http.Get(ts.URL + "/api/time")
	if err != nil || resTime.StatusCode != http.StatusOK {
		t.Fatalf("GET /api/time failed: status %v, err %v", resTime.StatusCode, err)
	}
	var timeResp map[string]interface{}
	_ = json.NewDecoder(resTime.Body).Decode(&timeResp)
	if _, ok := timeResp["serverMs"].(float64); !ok {
		t.Fatalf("Expected numeric serverMs")
	}

	// 3. Create Party
	createBody := map[string]string{
		"userId":      "u_alice",
		"deviceId":    "d_alice",
		"displayName": "Alice",
	}
	b, _ := json.Marshal(createBody)
	createRes, err := http.Post(ts.URL+"/api/parties", "application/json", bytes.NewReader(b))
	if err != nil || createRes.StatusCode != http.StatusCreated {
		t.Fatalf("POST /api/parties failed: status %v, err %v", createRes.StatusCode, err)
	}
	var partyResp map[string]interface{}
	_ = json.NewDecoder(createRes.Body).Decode(&partyResp)

	code, _ := partyResp["code"].(string)
	token, _ := partyResp["token"].(string)
	if code == "" || token == "" {
		t.Fatalf("Expected code and token in response")
	}

	// 4. Join Party
	joinBody := map[string]string{
		"userId":      "u_bob",
		"deviceId":    "d_bob",
		"displayName": "Bob",
	}
	jb, _ := json.Marshal(joinBody)
	joinRes, err := http.Post(fmt.Sprintf("%s/api/parties/%s/join", ts.URL, code), "application/json", bytes.NewReader(jb))
	if err != nil || joinRes.StatusCode != http.StatusOK {
		t.Fatalf("POST /api/parties/%s/join failed: status %v", code, joinRes.StatusCode)
	}

	// 5. Get Party with token
	req, _ := http.NewRequest("GET", fmt.Sprintf("%s/api/parties/%s", ts.URL, code), nil)
	req.Header.Set("Authorization", "Bearer "+token)
	getRes, err := http.DefaultClient.Do(req)
	if err != nil || getRes.StatusCode != http.StatusOK {
		t.Fatalf("GET /api/parties/%s failed with token: status %v", code, getRes.StatusCode)
	}

	// 6. Get Party without token should be 401
	unauthReq, _ := http.NewRequest("GET", fmt.Sprintf("%s/api/parties/%s", ts.URL, code), nil)
	unauthRes, err := http.DefaultClient.Do(unauthReq)
	if err != nil || unauthRes.StatusCode != http.StatusUnauthorized {
		t.Fatalf("Expected 401 Unauthorized, got %v", unauthRes.StatusCode)
	}
}

func TestWebSocketFlow(t *testing.T) {
	ts := setupTestServer()
	defer ts.Close()

	// Create Party
	createBody := map[string]string{
		"userId":      "u1",
		"deviceId":    "d1",
		"displayName": "Host",
	}
	b, _ := json.Marshal(createBody)
	res, _ := http.Post(ts.URL+"/api/parties", "application/json", bytes.NewReader(b))
	var pResp map[string]interface{}
	_ = json.NewDecoder(res.Body).Decode(&pResp)
	code := pResp["code"].(string)
	token := pResp["token"].(string)

	// Connect WebSocket
	u, _ := url.Parse(ts.URL)
	u.Scheme = "ws"
	u.Path = fmt.Sprintf("/ws/parties/%s", code)
	headers := http.Header{}
	headers.Set("Authorization", "Bearer "+token)
	ws, _, err := websocket.DefaultDialer.Dial(u.String(), headers)
	if err != nil {
		t.Fatalf("WebSocket connection failed: %v", err)
	}
	defer ws.Close()

	// 1. Should receive welcome frame
	var welcome map[string]interface{}
	_ = ws.SetReadDeadline(time.Now().Add(2 * time.Second))
	if err := ws.ReadJSON(&welcome); err != nil {
		t.Fatalf("Failed to read welcome frame: %v", err)
	}
	if welcome["type"] != protocol.FrameWelcome {
		t.Fatalf("Expected welcome frame, got: %v", welcome["type"])
	}

	// 2. May receive members frame from broadcast
	_ = ws.SetReadDeadline(time.Now().Add(500 * time.Millisecond))
	var nextFrame map[string]interface{}
	if err := ws.ReadJSON(&nextFrame); err == nil {
		if nextFrame["type"] != protocol.FrameMembers && nextFrame["type"] != protocol.FrameState {
			t.Logf("Received broadcast frame: %v", nextFrame["type"])
		}
	}

	// 3. Send Ping, expect Pong
	ping := map[string]interface{}{
		"type":     protocol.FramePing,
		"clientMs": 123456789,
	}
	if err := ws.WriteJSON(ping); err != nil {
		t.Fatalf("Failed to write ping: %v", err)
	}

	var pong map[string]interface{}
	for {
		_ = ws.SetReadDeadline(time.Now().Add(2 * time.Second))
		if err := ws.ReadJSON(&pong); err != nil {
			t.Fatalf("Failed to read pong: %v", err)
		}
		if pong["type"] == protocol.FramePong {
			break
		}
	}
	if pong["clientMs"] != float64(123456789) {
		t.Errorf("Expected pong clientMs to match, got %v", pong["clientMs"])
	}

	// 4. Send queueAdd control
	addControl := map[string]interface{}{
		"type":   protocol.FrameControl,
		"action": protocol.ActionQueueAdd,
		"track": map[string]interface{}{
			"videoId": "abc_song",
			"title":   "Test Song",
			"artist":  "Artist",
		},
	}
	if err := ws.WriteJSON(addControl); err != nil {
		t.Fatalf("Failed to send queueAdd: %v", err)
	}

	// Read until queue frame or state frame received
	var receivedQueue bool
	for i := 0; i < 5; i++ {
		_ = ws.SetReadDeadline(time.Now().Add(2 * time.Second))
		var f map[string]interface{}
		if err := ws.ReadJSON(&f); err != nil {
			break
		}
		if f["type"] == protocol.FrameQueue {
			receivedQueue = true
			qData, _ := f["queue"].(map[string]interface{})
			items, _ := qData["items"].([]interface{})
			if len(items) != 1 {
				t.Errorf("Expected 1 item in queue, got %d", len(items))
			}
			break
		}
	}
	if !receivedQueue {
		t.Fatalf("Expected queue broadcast after queueAdd")
	}
}

func TestCreateRateLimiter(t *testing.T) {
	limiter := newIPRateLimiter(time.Minute, 2, 100)
	if !limiter.Allow("203.0.113.10") || !limiter.Allow("203.0.113.10") {
		t.Fatal("expected the first two creations from an IP to be allowed")
	}
	if limiter.Allow("203.0.113.10") {
		t.Fatal("expected the third creation from an IP to be rate limited")
	}
	if !limiter.Allow("203.0.113.11") {
		t.Fatal("expected a separate IP to have its own allowance")
	}
}

func TestRateLimiterFreesExpiredEntriesWhenFull(t *testing.T) {
	limiter := newIPRateLimiter(time.Minute, 5, 1)
	if !limiter.Allow("203.0.113.20") {
		t.Fatal("expected the first IP to fit")
	}
	if limiter.Allow("203.0.113.21") {
		t.Fatal("expected a second IP to be refused while the table is full")
	}
	// Age the only entry past the window; a full table must sweep it to make room.
	entry := limiter.entries["203.0.113.20"]
	entry.started = entry.started.Add(-2 * time.Minute)
	limiter.entries["203.0.113.20"] = entry
	if !limiter.Allow("203.0.113.21") {
		t.Fatal("expected the expired entry to be swept for the new IP")
	}
}

func postPresence(t *testing.T, ts *httptest.Server, body string, origin string) *http.Response {
	t.Helper()
	req, _ := http.NewRequest(http.MethodPost, ts.URL+"/api/presence", strings.NewReader(body))
	req.Header.Set("Content-Type", "application/json")
	if origin != "" {
		req.Header.Set("Origin", origin)
	}
	res, err := http.DefaultClient.Do(req)
	if err != nil {
		t.Fatalf("POST /api/presence failed: %v", err)
	}
	return res
}

func liveStats(t *testing.T, ts *httptest.Server) presence.Counts {
	t.Helper()
	res, err := http.Get(ts.URL + "/api/stats/live")
	if err != nil || res.StatusCode != http.StatusOK {
		t.Fatalf("GET /api/stats/live failed: status %v, err %v", res.StatusCode, err)
	}
	if got := res.Header.Get("Access-Control-Allow-Origin"); got != "*" {
		t.Fatalf("stats must be readable from any site, got Access-Control-Allow-Origin %q", got)
	}
	var counts presence.Counts
	if err := json.NewDecoder(res.Body).Decode(&counts); err != nil {
		t.Fatalf("decode stats: %v", err)
	}
	return counts
}

func TestPresence(t *testing.T) {
	presenceTracker = presence.NewTracker(6*time.Minute, 1000)
	presenceLimiter = newIPRateLimiter(time.Minute, 100, 100)
	ts := setupTestServer()
	defer ts.Close()

	const phone = "3f2b8c1e-9a4d-4e6f-8b7a-1c2d3e4f5a6b"
	const pc = "7c1d2e3f-4a5b-4c6d-8e7f-9a0b1c2d3e4f"

	res := postPresence(t, ts, `{"id":"`+phone+`","platform":"android","open":true}`, "")
	if res.StatusCode != http.StatusOK {
		t.Fatalf("android ping: status %d", res.StatusCode)
	}
	var reply map[string]int
	_ = json.NewDecoder(res.Body).Decode(&reply)
	if reply["intervalSec"] != config.PresenceIntervalSec {
		t.Fatalf("expected intervalSec %d, got %v", config.PresenceIntervalSec, reply)
	}
	postPresence(t, ts, `{"id":"`+pc+`","platform":"pc","open":true}`, "")
	// The same install pinging again is still one install.
	postPresence(t, ts, `{"id":"`+phone+`","platform":"android","open":true}`, "")

	presenceTracker.Sweep(clock.NowMs())
	if got := liveStats(t, ts); got.Online != 2 || got.Android != 1 || got.PC != 1 {
		t.Fatalf("got %+v, want 2 online (1 android, 1 pc)", got)
	}

	postPresence(t, ts, `{"id":"`+pc+`","platform":"pc","open":false}`, "")
	presenceTracker.Sweep(clock.NowMs())
	if got := liveStats(t, ts); got.Online != 1 || got.PC != 0 {
		t.Fatalf("got %+v, want the closed pc gone", got)
	}

	// The web player counts as its own platform, from its allowed origin only.
	const web = "5a6b7c8d-1e2f-4a3b-9c4d-0e1f2a3b4c5d"
	const webOrigin = "https://web.example.test"
	prev := config.AllowedOrigins
	config.AllowedOrigins = []string{webOrigin}
	defer func() { config.AllowedOrigins = prev }()
	webPing := `{"id":"` + web + `","platform":"browser","open":true}`
	if res := postPresence(t, ts, webPing, webOrigin); res.StatusCode != http.StatusOK {
		t.Fatalf("browser ping: status %d", res.StatusCode)
	}
	presenceTracker.Sweep(clock.NowMs())
	if got := liveStats(t, ts); got.Online != 2 || got.Android != 1 || got.Browser != 1 {
		t.Fatalf("got %+v, want 2 online (1 android, 1 browser)", got)
	}
	for name, origin := range map[string]string{"no origin": "", "other origin": "https://example.com"} {
		if res := postPresence(t, ts, webPing, origin); res.StatusCode != http.StatusForbidden {
			t.Errorf("browser ping with %s: status %d, want 403", name, res.StatusCode)
		}
	}
	if res := postPresence(t, ts, `{"id":"`+pc+`","platform":"pc","open":true}`, webOrigin); res.StatusCode != http.StatusForbidden {
		t.Errorf("native platform from the web origin: status %d, want 403", res.StatusCode)
	}
	postPresence(t, ts, `{"id":"`+web+`","platform":"browser","open":false}`, webOrigin)
	presenceTracker.Sweep(clock.NowMs())
	if got := liveStats(t, ts); got.Online != 1 || got.Browser != 0 {
		t.Fatalf("got %+v, want the closed browser gone", got)
	}

	rejected := []struct {
		name   string
		body   string
		origin string
		status int
	}{
		{"unknown platform", `{"id":"` + pc + `","platform":"ios","open":true}`, "", http.StatusUnprocessableEntity},
		{"desktop is not a platform name", `{"id":"` + pc + `","platform":"desktop","open":true}`, "", http.StatusUnprocessableEntity},
		{"bad id", `{"id":"abc","platform":"pc","open":true}`, "", http.StatusUnprocessableEntity},
		{"missing open", `{"id":"` + pc + `","platform":"pc"}`, "", http.StatusUnprocessableEntity},
		{"from a browser", `{"id":"` + pc + `","platform":"pc","open":true}`, "https://example.com", http.StatusForbidden},
	}
	for _, c := range rejected {
		if res := postPresence(t, ts, c.body, c.origin); res.StatusCode != c.status {
			t.Errorf("%s: status %d, want %d", c.name, res.StatusCode, c.status)
		}
	}
	presenceTracker.Sweep(clock.NowMs())
	if got := liveStats(t, ts); got.Online != 1 {
		t.Fatalf("rejected pings changed the count: %+v", got)
	}
}

func TestPresenceRateLimit(t *testing.T) {
	presenceTracker = presence.NewTracker(6*time.Minute, 1000)
	presenceLimiter = newIPRateLimiter(time.Minute, 2, 100)
	ts := setupTestServer()
	defer ts.Close()

	body := `{"id":"3f2b8c1e-9a4d-4e6f-8b7a-1c2d3e4f5a6b","platform":"android","open":true}`
	postPresence(t, ts, body, "")
	postPresence(t, ts, body, "")
	if res := postPresence(t, ts, body, ""); res.StatusCode != http.StatusTooManyRequests {
		t.Fatalf("third ping in a minute: status %d, want 429", res.StatusCode)
	}
}

func TestLiveBadge(t *testing.T) {
	presenceTracker = presence.NewTracker(6*time.Minute, 1000)
	presenceLimiter = newIPRateLimiter(time.Minute, 100, 100)
	ts := setupTestServer()
	defer ts.Close()

	postPresence(t, ts, `{"id":"3f2b8c1e-9a4d-4e6f-8b7a-1c2d3e4f5a6b","platform":"android","open":true}`, "")
	presenceTracker.Sweep(clock.NowMs())

	res, err := http.Get(ts.URL + "/api/stats/live/badge.svg")
	if err != nil || res.StatusCode != http.StatusOK {
		t.Fatalf("GET badge failed: status %v, err %v", res.StatusCode, err)
	}
	// GitHub's camo proxy only refetches when the origin says not to cache.
	if got := res.Header.Get("Cache-Control"); !strings.Contains(got, "no-cache") {
		t.Fatalf("badge must not be cached, got Cache-Control %q", got)
	}
	var body bytes.Buffer
	_, _ = body.ReadFrom(res.Body)
	// shields.io's own render of "LISTENING NOW: 1", so the badge looks unchanged.
	want := `<svg xmlns="http://www.w3.org/2000/svg" width="156.5" height="28" role="img" aria-label="LISTENING NOW: 1"><title>LISTENING NOW: 1</title><g shape-rendering="crispEdges"><rect width="124.25" height="28" fill="#0d1117"/><rect x="124.25" width="32.25" height="28" fill="#fb4f67"/></g><g fill="#fff" text-anchor="middle" font-family="Verdana,Geneva,DejaVu Sans,sans-serif" text-rendering="geometricPrecision" font-size="100"><text transform="scale(.1)" x="621.25" y="175" textLength="1002.5">LISTENING NOW</text><text transform="scale(.1)" x="1403.75" y="175" textLength="82.5" font-weight="bold">1</text></g></svg>`
	if body.String() != want {
		t.Fatalf("badge svg differs from shields:\n got %s\nwant %s", body.String(), want)
	}
}

func TestRequestOrigin(t *testing.T) {
	r := httptest.NewRequest("GET", "http://example.com/invite/ABC123", nil)
	r.Header.Set("X-Forwarded-Proto", "https")
	// As cloudflared or Caddy on the same machine would reach it: loopback is
	// one of the default trusted proxy ranges.
	r.RemoteAddr = "127.0.0.1:41234"

	// Without JAM_TRUST_PROXY the forwarded proto is ignored.
	if got := requestOrigin(r); got != "http://example.com" {
		t.Errorf("Expected http://example.com, got %s", got)
	}

	config.TrustProxy = true
	t.Cleanup(func() { config.TrustProxy = false })
	if got := requestOrigin(r); got != "https://example.com" {
		t.Errorf("Expected https://example.com, got %s", got)
	}

	// Even with JAM_TRUST_PROXY, a peer outside the trusted proxy ranges
	// can't claim https for itself.
	untrusted := httptest.NewRequest("GET", "http://example.com/invite/ABC123", nil)
	untrusted.Header.Set("X-Forwarded-Proto", "https")
	untrusted.RemoteAddr = "203.0.113.7:41234"
	if got := requestOrigin(untrusted); got != "http://example.com" {
		t.Errorf("Expected an untrusted peer's forwarded proto to be ignored, got %s", got)
	}

	// An explicit public origin wins over request headers.
	config.PublicOrigin = "https://party.example.com"
	t.Cleanup(func() { config.PublicOrigin = "" })
	if got := requestOrigin(r); got != "https://party.example.com" {
		t.Errorf("Expected https://party.example.com, got %s", got)
	}

	// When unset it falls back to inference.
	config.PublicOrigin = ""
	if got := requestOrigin(r); got != "https://example.com" {
		t.Errorf("Expected fallback to https://example.com, got %s", got)
	}
}

func TestInviteDeepLinkUsesPublicOrigin(t *testing.T) {
	ts := setupTestServer()
	defer ts.Close()

	p, err := store.Create()
	if err != nil {
		t.Fatalf("Party creation failed: %v", err)
	}

	config.PublicOrigin = "https://party.example.com"
	t.Cleanup(func() { config.PublicOrigin = "" })

	res, err := http.Get(ts.URL + "/invite/" + p.Code)
	if err != nil {
		t.Fatalf("GET /invite/%s failed: %v", p.Code, err)
	}
	buf := new(bytes.Buffer)
	_, _ = buf.ReadFrom(res.Body)
	content := buf.String()

	if !strings.Contains(content, "server=https%3A%2F%2Fparty.example.com") {
		t.Errorf("Expected deep link to carry the public origin, got: %s", content)
	}
	if strings.Contains(content, "server=http%3A") {
		t.Errorf("Expected no http server URL in deep link, got: %s", content)
	}
}

func TestInviteLandingReadsCodeGluedToShareText(t *testing.T) {
	ts := setupTestServer()
	defer ts.Close()

	p, err := store.Create()
	if err != nil {
		t.Fatalf("Party creation failed: %v", err)
	}

	// 1.10.1 shared the link, a blank line and the text; some apps joined them.
	res, err := http.Get(ts.URL + "/invite/" + p.Code + "Escucha%20conmigo%20en%20BitChord")
	if err != nil {
		t.Fatalf("GET failed: %v", err)
	}
	if res.StatusCode != http.StatusOK {
		t.Errorf("Expected the party to be found by its first characters, got %d", res.StatusCode)
	}
}

func TestInviteLanding(t *testing.T) {
	ts := setupTestServer()
	defer ts.Close()

	// 1. Non-existent party
	res, err := http.Get(ts.URL + "/invite/ZZZZZZ")
	if err != nil {
		t.Fatalf("GET /invite/ZZZZZZ failed: %v", err)
	}
	if res.StatusCode != http.StatusNotFound {
		t.Errorf("Expected 404 for non-existent party, got %d", res.StatusCode)
	}

	// 2. Create an active party directly in store
	p, err := store.Create()
	if err != nil {
		t.Fatalf("Party creation failed: %v", err)
	}
	code := p.Code

	// 3. Active party landing page
	resActive, err := http.Get(ts.URL + "/invite/" + code)
	if err != nil {
		t.Fatalf("GET /invite/%s failed: %v", code, err)
	}
	if resActive.StatusCode != http.StatusOK {
		t.Errorf("Expected 200 for active party invite, got %d", resActive.StatusCode)
	}
	buf := new(bytes.Buffer)
	_, _ = buf.ReadFrom(resActive.Body)
	content := buf.String()

	expectedDeepLinkPrefix := "bitchord://party/" + code
	if !strings.Contains(content, expectedDeepLinkPrefix) {
		t.Errorf("Expected HTML content to contain deep link %s", expectedDeepLinkPrefix)
	}
	if !strings.Contains(content, code) {
		t.Errorf("Expected HTML content to contain party code %s", code)
	}
}

// A browser offers the token as a subprotocol (it cannot set Authorization on
// a WebSocket). The server answers with the protocol name alone, never the token.
func TestWebSocketTokenAsSubprotocol(t *testing.T) {
	ts := setupTestServer()
	defer ts.Close()

	b, _ := json.Marshal(map[string]string{"userId": "u1", "deviceId": "d1", "displayName": "Host"})
	res, _ := http.Post(ts.URL+"/api/parties", "application/json", bytes.NewReader(b))
	var created map[string]interface{}
	_ = json.NewDecoder(res.Body).Decode(&created)
	code := created["code"].(string)
	token := created["token"].(string)

	u, _ := url.Parse(ts.URL)
	u.Scheme = "ws"
	u.Path = fmt.Sprintf("/ws/parties/%s", code)

	dialer := websocket.Dialer{Subprotocols: []string{socketProtocol, socketTokenPrefix + token}}
	ws, resp, err := dialer.Dial(u.String(), nil)
	if err != nil {
		t.Fatalf("WebSocket with a subprotocol token failed: %v", err)
	}
	defer ws.Close()
	if got := resp.Header.Get("Sec-WebSocket-Protocol"); got != socketProtocol {
		t.Fatalf("expected the server to answer %q, got %q", socketProtocol, got)
	}
	var welcome map[string]interface{}
	_ = ws.SetReadDeadline(time.Now().Add(2 * time.Second))
	if err := ws.ReadJSON(&welcome); err != nil || welcome["type"] != protocol.FrameWelcome {
		t.Fatalf("expected a welcome frame, got %v (%v)", welcome["type"], err)
	}

	bad := websocket.Dialer{Subprotocols: []string{socketProtocol, socketTokenPrefix + "nottherighttoken"}}
	// A wrong token is refused inside the socket (error frame, then close 4401), which a browser
	// can read and a refused handshake would hide from it.
	refusedWs, _, err := bad.Dial(u.String(), nil)
	if err != nil {
		t.Fatalf("dial with a wrong subprotocol token: %v", err)
	}
	defer refusedWs.Close()
	if closeCode, frames := closeCodeAfter(t, refusedWs); closeCode != protocol.CloseBadToken || !hasFrame(frames, protocol.FrameError, "error", "bad_token") {
		t.Fatalf("expected bad_token and close %d for a wrong subprotocol token, got %d %v", protocol.CloseBadToken, closeCode, frames)
	}
}

func TestInfoListsFeatures(t *testing.T) {
	ts := setupTestServer()
	defer ts.Close()

	res, err := http.Get(ts.URL + "/api/info")
	if err != nil || res.StatusCode != http.StatusOK {
		t.Fatalf("GET /api/info failed: %v %v", res, err)
	}
	var info struct {
		Flavor   string   `json:"flavor"`
		Protocol int      `json:"protocol"`
		Features []string `json:"features"`
	}
	if err := json.NewDecoder(res.Body).Decode(&info); err != nil {
		t.Fatalf("decode: %v", err)
	}
	if info.Flavor != "bitchord-x" || info.Protocol != 1 {
		t.Fatalf("unexpected identity: %+v", info)
	}
	found := false
	for _, f := range info.Features {
		if f == "preview" {
			found = true
		}
	}
	if !found {
		t.Fatalf("expected preview among features, got %v", info.Features)
	}
}

func TestAssetLinks(t *testing.T) {
	ts := setupTestServer()
	defer ts.Close()

	saved := config.AndroidAppLinks
	defer func() { config.AndroidAppLinks = saved }()

	config.AndroidAppLinks = nil
	res, _ := http.Get(ts.URL + "/.well-known/assetlinks.json")
	if res.StatusCode != http.StatusNotFound {
		t.Fatalf("expected 404 with no app links, got %d", res.StatusCode)
	}

	fp := strings.Repeat("AB:", 31) + "AB"
	config.AndroidAppLinks = []config.AppLink{{Package: "com.music.bitchord", Fingerprint: fp}}
	res, _ = http.Get(ts.URL + "/.well-known/assetlinks.json")
	if res.StatusCode != http.StatusOK {
		t.Fatalf("expected 200, got %d", res.StatusCode)
	}
	var statements []map[string]interface{}
	_ = json.NewDecoder(res.Body).Decode(&statements)
	target := statements[0]["target"].(map[string]interface{})
	if target["package_name"] != "com.music.bitchord" {
		t.Fatalf("unexpected statement: %v", statements)
	}
}

func TestClientIPHeaderWinsBehindTrustedProxy(t *testing.T) {
	savedTrust, savedHeader := config.TrustProxy, config.ClientIPHeader
	defer func() { config.TrustProxy, config.ClientIPHeader = savedTrust, savedHeader }()

	r := httptest.NewRequest("GET", "/", nil)
	r.RemoteAddr = "10.0.0.2:1234"
	r.Header.Set("X-Forwarded-For", "6.6.6.6, 1.2.3.4")
	r.Header.Set("CF-Connecting-IP", "1.2.3.4")

	config.TrustProxy, config.ClientIPHeader = true, "CF-Connecting-IP"
	if got := clientIP(r); got != "1.2.3.4" {
		t.Fatalf("expected the header's address, got %s", got)
	}
	config.TrustProxy = false
	if got := clientIP(r); got != "10.0.0.2" {
		t.Fatalf("expected the peer without a trusted proxy, got %s", got)
	}
}

func TestSetListeningIsPerMember(t *testing.T) {
	ts := setupTestServer()
	defer ts.Close()

	b, _ := json.Marshal(map[string]string{"userId": "u1", "deviceId": "d1", "displayName": "Host"})
	res, _ := http.Post(ts.URL+"/api/parties", "application/json", bytes.NewReader(b))
	var created map[string]interface{}
	_ = json.NewDecoder(res.Body).Decode(&created)
	code := created["code"].(string)
	token := created["token"].(string)

	u, _ := url.Parse(ts.URL)
	u.Scheme = "ws"
	u.Path = fmt.Sprintf("/ws/parties/%s", code)
	headers := http.Header{}
	headers.Set("Authorization", "Bearer "+token)
	ws, _, err := websocket.DefaultDialer.Dial(u.String(), headers)
	if err != nil {
		t.Fatalf("WebSocket connection failed: %v", err)
	}
	defer ws.Close()

	playsAudio := func(frame map[string]interface{}) (bool, bool) {
		members, _ := frame["members"].([]interface{})
		if len(members) == 0 {
			return false, false
		}
		m, _ := members[0].(map[string]interface{})
		v, ok := m["playsAudio"].(bool)
		return v, ok
	}

	// Everyone plays aloud until they say otherwise.
	if err := ws.WriteJSON(map[string]interface{}{"type": protocol.FrameControl, "action": protocol.ActionSetListening, "enabled": false}); err != nil {
		t.Fatalf("send: %v", err)
	}
	var silent bool
	for i := 0; i < 8 && !silent; i++ {
		_ = ws.SetReadDeadline(time.Now().Add(2 * time.Second))
		var f map[string]interface{}
		if err := ws.ReadJSON(&f); err != nil {
			break
		}
		if f["type"] == protocol.FrameMembers {
			if v, ok := playsAudio(f); ok && !v {
				silent = true
			}
		}
	}
	if !silent {
		t.Fatalf("expected a members frame with playsAudio=false after setListening")
	}
}


func TestPreviewCountsPeopleNotDevices(t *testing.T) {
	p, err := store.CreateWithLimits(config.MaxParties, 2)
	if err != nil {
		t.Fatal(err)
	}
	defer store.Drop(p.Code)
	proof := strings.Repeat("a", 64)
	p.Lock()
	_, _ = p.JoinAs("ana", "phone", "Ana", nil, proof, "Pixel", "")
	_, _ = p.JoinAs("ana", "pc", "Ana", nil, proof, "IOP", "")
	p.Unlock()

	mux := http.NewServeMux()
	mux.HandleFunc("GET /api/parties/{code}/preview", handlePreviewParty)
	rec := httptest.NewRecorder()
	mux.ServeHTTP(rec, httptest.NewRequest("GET", "/api/parties/"+p.Code+"/preview", nil))

	var got struct {
		MemberCount int           `json:"memberCount"`
		IsFull      bool          `json:"isFull"`
		Members     []interface{} `json:"members"`
	}
	if err := json.Unmarshal(rec.Body.Bytes(), &got); err != nil {
		t.Fatalf("%v: %s", err, rec.Body.String())
	}
	if got.MemberCount != 1 || got.IsFull || len(got.Members) != 1 {
		t.Fatalf("one person on two devices is one face and one seat of two: %+v", got)
	}
}

// A minimal-level app is still counted as open, under its per-day ID, and its
// error report needs nothing but a type: no ID, no message, no device.
func TestMinimalTelemetry(t *testing.T) {
	presenceTracker = presence.NewTracker(6*time.Minute, 1000)
	presenceLimiter = newIPRateLimiter(time.Minute, 100, 100)
	telemetryLimiter = newIPRateLimiter(time.Minute, 100, 100)
	mux := http.NewServeMux()
	mux.HandleFunc("POST /api/presence", handlePresence)
	mux.HandleFunc("POST /api/telemetry/error", handleTelemetryError)
	mux.HandleFunc("GET /api/stats/live", handleLiveStats)
	ts := httptest.NewServer(corsMiddleware(mux))
	defer ts.Close()

	res := postPresence(t, ts, `{"id":"3f2b8c1e-0d4a-4a55-9f0e-1c2d3e4f5a6b","platform":"android","open":true,"version":"1.10.1","level":"minimal"}`, "")
	if res.StatusCode != http.StatusOK {
		t.Fatalf("minimal presence: status %d", res.StatusCode)
	}
	presenceTracker.Sweep(clock.NowMs())
	if got := liveStats(t, ts).Online; got != 1 {
		t.Fatalf("a minimal device counts toward the live total, got %d", got)
	}

	post := func(body string) int {
		res, err := http.Post(ts.URL+"/api/telemetry/error", "application/json", strings.NewReader(body))
		if err != nil {
			t.Fatalf("POST error report: %v", err)
		}
		return res.StatusCode
	}
	if code := post(`{"platform":"android","appVersion":"1.10.1","errorType":"uncaught_crash","errorMessage":"uncaught_crash","level":"minimal"}`); code != http.StatusAccepted {
		t.Fatalf("a minimal report with only a type should be accepted, got %d", code)
	}
	if code := post(`{"platform":"android","appVersion":"1.10.1","level":"minimal"}`); code != http.StatusUnprocessableEntity {
		t.Fatalf("a minimal report still needs its type, got %d", code)
	}
	if code := post(`{"platform":"android","appVersion":"1.10.1","errorType":"uncaught_crash"}`); code != http.StatusUnprocessableEntity {
		t.Fatalf("a full report still needs its message, got %d", code)
	}
}

func TestDebianTelemetry(t *testing.T) {
	presenceTracker = presence.NewTracker(6*time.Minute, 1000)
	presenceLimiter = newIPRateLimiter(time.Minute, 100, 100)
	telemetryLimiter = newIPRateLimiter(time.Minute, 100, 100)
	mux := http.NewServeMux()
	mux.HandleFunc("POST /api/presence", handlePresence)
	mux.HandleFunc("POST /api/telemetry/error", handleTelemetryError)
	mux.HandleFunc("GET /api/stats/live", handleLiveStats)
	ts := httptest.NewServer(corsMiddleware(mux))
	defer ts.Close()

	// Deb package presence ping connects and counts toward live active connections
	res := postPresence(t, ts, `{"id":"a1b2c3d4-e5f6-4a5b-8c9d-0e1f2a3b4c5d","platform":"pc","open":true,"version":"1.10.1","packageFormat":"deb"}`, "")
	if res.StatusCode != http.StatusOK {
		t.Fatalf("deb presence: status %d", res.StatusCode)
	}
	presenceTracker.Sweep(clock.NowMs())
	stats := liveStats(t, ts)
	if stats.Online != 1 || stats.PC != 1 {
		t.Fatalf("deb installation should be visible in live connections, got online=%d, pc=%d", stats.Online, stats.PC)
	}

	// Errors from deb package must still be accepted and processed
	errRes, err := http.Post(ts.URL+"/api/telemetry/error", "application/json", strings.NewReader(`{
		"id": "a1b2c3d4-e5f6-4a5b-8c9d-0e1f2a3b4c5d",
		"platform": "pc",
		"appVersion": "1.10.1",
		"errorType": "audio_engine_crash",
		"errorMessage": "pulse audio sink failure",
		"packageFormat": "deb"
	}`))
	if err != nil {
		t.Fatalf("POST deb error report failed: %v", err)
	}
	if errRes.StatusCode != http.StatusAccepted {
		t.Fatalf("deb error report should be accepted, got status %d", errRes.StatusCode)
	}
}

// Guessing codes is bounded per address: unknown codes answer 404 a few times, then 429, while
// the same address can still reach a party it has the code of.
func TestUnknownCodesAreRateLimited(t *testing.T) {
	ts := setupTestServer()
	defer ts.Close()
	code, token := createTestParty(t, ts.URL, "host")
	body := []byte(`{"userId":"g","deviceId":"dev-g","displayName":"g"}`)
	statuses := make([]int, 0, 11)
	for i := 0; i < 11; i++ {
		res, err := http.Post(ts.URL+"/api/parties/ZZZZZ"+fmt.Sprint(i%10)+"/join", "application/json", bytes.NewReader(body))
		if err != nil {
			t.Fatalf("join: %v", err)
		}
		res.Body.Close()
		statuses = append(statuses, res.StatusCode)
	}
	for i, status := range statuses[:10] {
		if status != http.StatusNotFound {
			t.Fatalf("guess %d answered %d, want 404 (all: %v)", i, status, statuses)
		}
	}
	if statuses[10] != http.StatusTooManyRequests {
		t.Fatalf("guess 11 answered %d, want 429", statuses[10])
	}
	req, _ := http.NewRequest(http.MethodGet, ts.URL+"/api/parties/"+code, nil)
	req.Header.Set("Authorization", "Bearer "+token)
	res, err := http.DefaultClient.Do(req)
	if err != nil {
		t.Fatalf("snapshot: %v", err)
	}
	res.Body.Close()
	if res.StatusCode != http.StatusOK {
		t.Fatalf("a known party answered %d after the guesses", res.StatusCode)
	}
}
