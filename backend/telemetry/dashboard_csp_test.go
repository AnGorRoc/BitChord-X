package telemetry

import (
	"net/http/httptest"
	"regexp"
	"strings"
	"testing"
)

// The dashboard runs only its own script: every load names a fresh nonce in the policy and on the
// page's one script tag, and inline handlers (which no nonce covers) are left out of the markup.
func TestDashboardRunsOnlyItsOwnScript(t *testing.T) {
	nonces := map[string]bool{}
	for i := 0; i < 2; i++ {
		rec := httptest.NewRecorder()
		serveDashboard(rec, httptest.NewRequest("GET", "/admin/overview", nil))
		policy := rec.Header().Get("Content-Security-Policy")
		m := regexp.MustCompile(`script-src 'nonce-([^']+)'`).FindStringSubmatch(policy)
		if m == nil {
			t.Fatalf("no script nonce in %q", policy)
		}
		page := rec.Body.String()
		if !strings.Contains(page, `<script nonce="`+m[1]+`">`) {
			t.Fatalf("the page's script does not carry the nonce %s", m[1])
		}
		if strings.Contains(page, "{{NONCE}}") {
			t.Fatalf("the placeholder was left in the page")
		}
		nonces[m[1]] = true
	}
	if len(nonces) != 2 {
		t.Fatalf("two loads shared a nonce")
	}
	if inline := regexp.MustCompile(`\son[a-z]+=["']`).FindString(string(dashboardHTML)); inline != "" {
		t.Fatalf("the dashboard has an inline handler (%s), which its policy blocks", inline)
	}
}
