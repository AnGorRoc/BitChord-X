package main

import (
	"io"
	"net/http"
	"regexp"
	"strings"
	"testing"
)

func getInvite(t *testing.T, url, language string) (*http.Response, string) {
	t.Helper()
	req, _ := http.NewRequest(http.MethodGet, url, nil)
	if language != "" {
		req.Header.Set("Accept-Language", language)
	}
	res, err := http.DefaultClient.Do(req)
	if err != nil {
		t.Fatalf("GET %s: %v", url, err)
	}
	defer res.Body.Close()
	body, _ := io.ReadAll(res.Body)
	return res, string(body)
}

func TestInvitePageSpeaksTheBrowsersLanguage(t *testing.T) {
	ts := setupTestServer()
	defer ts.Close()
	code, _ := createTestParty(t, ts.URL, "Ana")

	res, es := getInvite(t, ts.URL+"/invite/"+code, "es-AR,es;q=0.9,en;q=0.8")
	if res.Header.Get("Content-Language") != "es" || !strings.Contains(es, "Ana te invitó a escuchar juntos") {
		t.Fatalf("a Spanish browser did not get the Spanish page:\n%s", es)
	}
	_, en := getInvite(t, ts.URL+"/invite/"+code, "fr-FR,fr;q=0.9")
	if !strings.Contains(en, "Ana invited you to listen together") {
		t.Fatalf("a browser in a language the page lacks did not get English:\n%s", en)
	}
}

// Chat apps build their preview card from the Open Graph tags; none of them may come out as the
// template's refusal marker.
func TestInvitePageHasALinkPreview(t *testing.T) {
	ts := setupTestServer()
	defer ts.Close()
	code, _ := createTestParty(t, ts.URL, "Ana")

	_, page := getInvite(t, ts.URL+"/invite/"+code, "en")
	for _, want := range []string{
		`property="og:title" content="Join party ` + code + ` on BitChord"`,
		`property="og:image" content="` + ts.URL + `/logo.png"`,
		`property="og:url" content="` + ts.URL + `/invite/` + code + `"`,
		`name="robots" content="noindex, nofollow"`,
	} {
		if !strings.Contains(page, want) {
			t.Errorf("missing %s", want)
		}
	}
	if strings.Contains(page, "ZgotmplZ") {
		t.Errorf("the template refused a value:\n%s", page)
	}
	logo, err := http.Get(ts.URL + "/logo.png")
	if err != nil || logo.StatusCode != http.StatusOK || logo.Header.Get("Content-Type") != "image/png" {
		t.Fatalf("the preview picture is not served: %v %v", logo, err)
	}
	logo.Body.Close()
}

// Only the page's own script runs: the policy names the nonce the script tag carries.
func TestInvitePageScriptMatchesItsPolicy(t *testing.T) {
	ts := setupTestServer()
	defer ts.Close()
	code, _ := createTestParty(t, ts.URL, "Ana")

	// Many loads: a nonce the template escapes (standard base64's "+") showed up in one in a few.
	for i := 0; i < 64; i++ {
		res, page := getInvite(t, ts.URL+"/invite/"+code, "")
		policy := regexp.MustCompile(`'nonce-([^']+)'`).FindStringSubmatch(res.Header.Get("Content-Security-Policy"))
		if policy == nil {
			t.Fatalf("no script nonce in the policy: %q", res.Header.Get("Content-Security-Policy"))
		}
		if !strings.Contains(page, `<script nonce="`+policy[1]+`">`) {
			t.Fatalf("the script does not carry the policy's nonce %s", policy[1])
		}
	}
	res, _ := getInvite(t, ts.URL+"/invite/"+code, "")
	if strings.Contains(res.Header.Get("Content-Security-Policy"), "script-src 'unsafe-inline'") {
		t.Fatalf("inline script is allowed")
	}
}

// What was typed in a broken link is shown once escaped, not twice.
func TestBrokenInviteLinkIsEscapedOnce(t *testing.T) {
	ts := setupTestServer()
	defer ts.Close()

	res, page := getInvite(t, ts.URL+"/invite/%3Cb%3E", "en")
	if res.StatusCode != http.StatusBadRequest {
		t.Fatalf("status %d, want 400", res.StatusCode)
	}
	if strings.Contains(page, "&amp;lt;") {
		t.Fatalf("the code was escaped twice:\n%s", page)
	}
	if strings.Contains(page, "<b>") {
		t.Fatalf("the code was not escaped:\n%s", page)
	}
	if !strings.Contains(page, "This link is incomplete") {
		t.Fatalf("no explanation on a broken link:\n%s", page)
	}
}

// A party that is full still opens the page, which says so before anyone tries.
func TestInvitePageSaysWhenThePartyIsFull(t *testing.T) {
	ts := setupTestServer()
	defer ts.Close()

	p, err := store.CreateWithLimits(0, 2)
	if err != nil {
		t.Fatalf("create: %v", err)
	}
	p.Lock()
	_, _ = p.Join("a", "dev-a", "A", nil, "")
	_, _ = p.Join("b", "dev-b", "B", nil, "")
	p.Unlock()

	_, page := getInvite(t, ts.URL+"/invite/"+p.Code, "en")
	if !strings.Contains(page, "This party is full (2 of 2)") {
		t.Fatalf("a full party is not flagged:\n%s", page)
	}
}
