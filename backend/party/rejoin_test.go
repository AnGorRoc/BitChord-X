package party

import (
	"strings"
	"testing"
)

// A device id is not a secret, so coming back as a device already in the party takes that
// membership's token or the account proof it joined with.

func rejoinDenied(t *testing.T, err error) {
	t.Helper()
	pe, ok := err.(*PartyError)
	if !ok || pe.Status != 401 || pe.Code != "rejoin_denied" {
		t.Fatalf("want 401 rejoin_denied, got %v", err)
	}
}

func TestARejoinWithoutTheTokenIsRefusedAndChangesNothing(t *testing.T) {
	p := NewPartyWithMaxMembers("REJ001", 5)
	host, _ := p.Join("ana", "ana-phone", "Ana", nil, "")
	token := host.Token

	_, err := p.Join("mallory", "ana-phone", "Mallory", nil, "")
	rejoinDenied(t, err)
	if host.DisplayName != "Ana" || host.UserId != "ana" || host.Token != token || !host.IsHost {
		t.Fatalf("a refused rejoin must leave the member as it was: %+v", host)
	}
	if len(p.Members) != 1 {
		t.Fatalf("a refused rejoin must not add a member: %d", len(p.Members))
	}
}

func TestARejoinWithAWrongTokenIsRefused(t *testing.T) {
	p := NewPartyWithMaxMembers("REJ002", 5)
	p.Join("ana", "ana-phone", "Ana", nil, "")
	_, err := p.Join("ana", "ana-phone", "Ana", nil, strings.Repeat("0", 48))
	rejoinDenied(t, err)
}

func TestAnotherMembersTokenDoesNotReclaimADevice(t *testing.T) {
	p := NewPartyWithMaxMembers("REJ003", 5)
	p.Join("ana", "ana-phone", "Ana", nil, "")
	beto, _ := p.Join("beto", "beto-phone", "Beto", nil, "")
	_, err := p.Join("beto", "ana-phone", "Beto", nil, beto.Token)
	rejoinDenied(t, err)
}

func TestATokenFromAnotherPartyDoesNotReclaimADevice(t *testing.T) {
	a := NewPartyWithMaxMembers("REJ004", 5)
	b := NewPartyWithMaxMembers("REJ005", 5)
	a.Join("ana", "ana-phone", "Ana", nil, "")
	foreign, _ := b.Join("ana", "ana-phone", "Ana", nil, "")
	_, err := a.Join("ana", "ana-phone", "Ana", nil, foreign.Token)
	rejoinDenied(t, err)
}

func TestTheSameAccountProofReclaimsItsDeviceWithoutTheToken(t *testing.T) {
	p := NewPartyWithMaxMembers("REJ006", 5)
	first := joinAs(t, p, "ana", "ana-phone", "Ana", proofAna, "Pixel")
	back, err := p.JoinAs("ana", "ana-phone", "Ana", nil, proofAna, "Pixel", "")
	if err != nil {
		t.Fatalf("the account that joined vouches for its own device: %v", err)
	}
	if back.MemberId != first.MemberId || back.Token != first.Token {
		t.Fatalf("it is the same membership, token kept")
	}
}

func TestADifferentAccountProofWithoutTheTokenIsRefused(t *testing.T) {
	p := NewPartyWithMaxMembers("REJ007", 5)
	ana := joinAs(t, p, "ana", "shared", "Ana", proofAna, "")
	_, err := p.JoinAs("beto", "shared", "Beto", nil, proofBeto, "", "")
	rejoinDenied(t, err)
	if _, still := p.Members[ana.MemberId]; !still {
		t.Fatalf("a refused switch must not remove the member it named")
	}
}

func TestAProofOnlyMatchesAMemberThatJoinedWithOne(t *testing.T) {
	p := NewPartyWithMaxMembers("REJ008", 5)
	p.Join("ana", "ana-phone", "Ana", nil, "")
	// No account key on the member: a proof proves nothing about it.
	_, err := p.JoinAs("ana", "ana-phone", "Ana", nil, proofAna, "", "")
	rejoinDenied(t, err)
}

func TestARemovedMembersTokenNoLongerReclaimsTheDevice(t *testing.T) {
	p := NewPartyWithMaxMembers("REJ009", 5)
	p.Join("ana", "ana-phone", "Ana", nil, "")
	beto, _ := p.Join("beto", "beto-phone", "Beto", nil, "")
	old := beto.Token
	p.Remove(beto.MemberId)

	fresh, err := p.Join("beto", "beto-phone", "Beto", nil, old)
	if err != nil {
		t.Fatalf("a device no longer in the party joins afresh: %v", err)
	}
	if fresh.Token == old || fresh.MemberId == beto.MemberId {
		t.Fatalf("a fresh join is a new membership with a new token")
	}
}
