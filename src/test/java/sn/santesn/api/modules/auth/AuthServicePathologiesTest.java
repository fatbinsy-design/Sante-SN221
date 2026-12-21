package sn.santesn.api.modules.auth;

import static org.junit.jupiter.api.Assertions.*;

import java.util.List;
import org.junit.jupiter.api.Test;
import sn.santesn.api.modules.auth.AuthDtos.AntecedentInput;
import sn.santesn.api.modules.auth.AuthDtos.RegisterPatientRequest;

class AuthServicePathologiesTest {

    @Test
    void allergiesEtAntecedentsRegroupes() {
        RegisterPatientRequest r = new RegisterPatientRequest("a@gmail.com", "Password1", "Awa Diop", "patient", "Awa", "Diop",
                "771234567", null, null, null, null, null, null, "Asthme",
                List.of("Pénicilline", " "), List.of(new AntecedentInput("chirurgical", "Appendicectomie", "2015", null)));
        assertEquals("Asthme\nAllergies: Pénicilline\nAntécédents: [chirurgical] Appendicectomie | Date: 2015",
                AuthService.buildAutresPathologies(r));
    }

    @Test
    void rienARegrouper() {
        RegisterPatientRequest r = new RegisterPatientRequest("a@gmail.com", "Password1", "Awa Diop", "patient", "Awa", "Diop",
                "771234567", null, null, null, null, null, null, null, null, null);
        assertNull(AuthService.buildAutresPathologies(r));
    }

    @Test
    void avatarAccepte() {
        assertTrue(AuthService.isValidAvatar("https://exemple.sn/photo.png"));
        assertTrue(AuthService.isValidAvatar("data:image/png;base64,AAAA"));
        assertFalse(AuthService.isValidAvatar("javascript:alert(1)"));
    }
}
