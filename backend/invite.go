package main

import (
	"crypto/rand"
	_ "embed"
	"encoding/base64"
	"fmt"
	"html/template"
	"net/http"
	"net/url"
	"strings"

	"github.com/KabirSinghBhatia/BitChord/backend/codes"
	"github.com/KabirSinghBhatia/BitChord/backend/telemetry"
)

// The invite page is what a shared party link opens in a browser: on an Android phone with the
// app it hands the link straight to the app, and everywhere else it says how to get in.

//go:embed web/invite.html
var inviteHTML string

var inviteTemplate = template.Must(template.New("invite").Parse(inviteHTML))

// downloadURL is where someone without the app gets it.
const downloadURL = "https://github.com/AnGorRoc/BitChord-X/releases"

// inviteText is every sentence the page says, in one language.
type inviteText struct {
	Lang          string
	TitleActive   string // the browser tab and the link preview; %s is the code
	TitleEnded    string
	Eyebrow       string // %d of %d people
	Live          string
	InvitedBy     string // %s is the host's name
	Invited       string
	Lede          string
	NowPlaying    string
	Paused        string
	CodeLabel     string
	Copy          string
	Copied        string
	Open          string
	Full          string // %d of %d
	FullHint      string
	Desktop       string
	Opening       string
	NotOpened     string
	NoApp         string
	Download      string
	EndedTitle    string
	EndedBody     string // %s is the code
	BadTitle      string
	BadBody       string
	PreviewActive string // link preview description
}

var inviteTexts = map[string]inviteText{
	"en": {
		Lang:          "en",
		TitleActive:   "Join party %s on BitChord",
		TitleEnded:    "Party not found · BitChord",
		Eyebrow:       "%d of %d people",
		Live:          "Live",
		InvitedBy:     "%s invited you to listen together",
		Invited:       "You're invited to listen together",
		Lede:          "Everyone hears the same song at the same moment, each on their own device.",
		NowPlaying:    "Playing now",
		Paused:        "Paused",
		CodeLabel:     "Party code",
		Copy:          "Copy",
		Copied:        "Copied",
		Open:          "Open in BitChord",
		Full:          "This party is full (%d of %d)",
		FullHint:      "Someone has to leave before you can join, or the host can make room.",
		Desktop:       "On a computer: open BitChord, go to Listen together and choose Join with a code.",
		Opening:       "Opening BitChord…",
		NotOpened:     "Nothing happened? Make sure BitChord is installed, then tap the button again.",
		NoApp:         "Don't have BitChord yet?",
		Download:      "Download it free",
		EndedTitle:    "This party has ended",
		EndedBody:     "No party on this server has the code %s anymore. Ask whoever invited you for a new link.",
		BadTitle:      "This link is incomplete",
		BadBody:       "A party link ends in a six-character code. Ask whoever invited you to send it again.",
		PreviewActive: "Listen to the same music at the same time. Tap to join in the BitChord app.",
	},
	"es": {
		Lang:          "es",
		TitleActive:   "Únete a la party %s en BitChord",
		TitleEnded:    "Party no encontrada · BitChord",
		Eyebrow:       "%d de %d personas",
		Live:          "En vivo",
		InvitedBy:     "%s te invitó a escuchar juntos",
		Invited:       "Te invitaron a escuchar juntos",
		Lede:          "Todos oyen la misma canción en el mismo momento, cada uno en su dispositivo.",
		NowPlaying:    "Sonando ahora",
		Paused:        "En pausa",
		CodeLabel:     "Código de la party",
		Copy:          "Copiar",
		Copied:        "Copiado",
		Open:          "Abrir en BitChord",
		Full:          "La party está llena (%d de %d)",
		FullHint:      "Alguien tiene que salir antes de que entres, o quien la creó puede hacer lugar.",
		Desktop:       "En la computadora: abre BitChord, ve a Escuchar juntos y elige Unirse con código.",
		Opening:       "Abriendo BitChord…",
		NotOpened:     "¿No pasó nada? Revisa que BitChord esté instalado y vuelve a tocar el botón.",
		NoApp:         "¿Todavía no tienes BitChord?",
		Download:      "Descárgalo gratis",
		EndedTitle:    "Esta party terminó",
		EndedBody:     "Ninguna party de este servidor tiene ya el código %s. Pide un enlace nuevo a quien te invitó.",
		BadTitle:      "Este enlace está incompleto",
		BadBody:       "Un enlace de party termina en un código de seis caracteres. Pide que te lo vuelvan a enviar.",
		PreviewActive: "Escuchen la misma música al mismo tiempo. Toca para unirte en la app BitChord.",
	},
}

// inviteLanguage picks the page's language from the browser's preferences: the first of them
// the page speaks, English when none.
func inviteLanguage(r *http.Request) inviteText {
	for _, part := range strings.Split(r.Header.Get("Accept-Language"), ",") {
		tag := strings.ToLower(strings.TrimSpace(strings.SplitN(part, ";", 2)[0]))
		if len(tag) >= 2 {
			if t, ok := inviteTexts[tag[:2]]; ok {
				return t
			}
		}
	}
	return inviteTexts["en"]
}

type invitePageData struct {
	T     inviteText
	Nonce string
	// State is "active", "ended" or "bad".
	State       string
	Code        string
	Title       string
	Description string
	PageURL     string
	ImageURL    string
	DownloadURL string
	DeepLink    template.URL
	IntentURI   template.URL
	Heading     string
	Eyebrow     string
	Full        string
	EndedBody   string
	TrackTitle  string
	TrackArtist string
	IsPlaying   bool
	IsFull      bool
}

// newNonce is URL-safe base64 without padding: standard base64's "+" comes out of the template as
// "&#43;", which a browser decodes but which no longer reads as the nonce the policy names.
func newNonce() string {
	b := make([]byte, 16)
	_, _ = rand.Read(b)
	return base64.RawURLEncoding.EncodeToString(b)
}

func handleInviteLogo(w http.ResponseWriter, r *http.Request) {
	w.Header().Set("Content-Type", "image/png")
	w.Header().Set("Cache-Control", "public, max-age=86400")
	_, _ = w.Write(telemetry.LogoPNG())
}

func handleInviteLanding(w http.ResponseWriter, r *http.Request) {
	raw := r.PathValue("code")
	code := codes.Normalise(raw)
	// Older apps shared the code glued to the message text that followed it, so a longer path is
	// read by its first characters.
	if runes := []rune(code); len(runes) > codes.CodeLength {
		code = string(runes[:codes.CodeLength])
	}
	t := inviteLanguage(r)
	origin := requestOrigin(r)
	nonce := newNonce()

	data := invitePageData{
		T:           t,
		Nonce:       nonce,
		Code:        code,
		ImageURL:    origin + "/logo.png",
		PageURL:     origin + "/invite/" + url.PathEscape(code),
		DownloadURL: downloadURL,
	}

	w.Header().Set("Content-Type", "text/html; charset=utf-8")
	w.Header().Set("Content-Language", t.Lang)
	w.Header().Set("Vary", "Accept-Language")
	// What a party is playing changes by the minute; a cached page would show the wrong song.
	w.Header().Set("Cache-Control", "no-store")
	w.Header().Set("Content-Security-Policy", "default-src 'none'; style-src 'unsafe-inline'; script-src 'nonce-"+nonce+"'; img-src 'self'; base-uri 'none'; form-action 'none'; frame-ancestors 'none'")

	status := http.StatusOK
	p := store.Find(code)
	switch {
	case len(code) != codes.CodeLength:
		status = http.StatusBadRequest
		data.State = "bad"
		// The template escapes it; what was typed is shown as typed, cut short.
		data.Code = truncateRunes(raw, 24)
		data.Title = t.TitleEnded
		data.Description = t.BadBody
	case p == nil:
		status = http.StatusNotFound
		data.State = "ended"
		data.Title = t.TitleEnded
		data.EndedBody = fmt.Sprintf(t.EndedBody, code)
		data.Description = data.EndedBody
	default:
		data.State = "active"
		data.Title = fmt.Sprintf(t.TitleActive, code)
		data.Description = t.PreviewActive
		deepLink := fmt.Sprintf("bitchord://party/%s?server=%s", url.PathEscape(code), url.QueryEscape(origin))
		intentURI := fmt.Sprintf("intent://party/%s?server=%s#Intent;scheme=bitchord;end", url.PathEscape(code), url.QueryEscape(origin))
		data.DeepLink = template.URL(deepLink)
		data.IntentURI = template.URL(intentURI)

		p.Lock()
		people, capacity := p.PersonCount(), p.MaxMembers
		host := ""
		if h := p.Host(); h != nil {
			host = h.DisplayName
		}
		if p.Playback != nil && p.Playback.Track != nil {
			data.TrackTitle = p.Playback.Track.Title
			data.TrackArtist = p.Playback.Track.Artist
			data.IsPlaying = p.Playback.IsPlaying
		}
		p.Unlock()

		data.Eyebrow = fmt.Sprintf(t.Eyebrow, people, capacity)
		data.IsFull = people >= capacity
		data.Full = fmt.Sprintf(t.Full, people, capacity)
		data.Heading = t.Invited
		if host != "" {
			data.Heading = fmt.Sprintf(t.InvitedBy, host)
			data.Description = data.Heading + ". " + t.PreviewActive
		}
	}

	w.WriteHeader(status)
	_ = inviteTemplate.Execute(w, data)
}

func truncateRunes(s string, n int) string {
	runes := []rune(s)
	if len(runes) > n {
		return string(runes[:n]) + "…"
	}
	return s
}
