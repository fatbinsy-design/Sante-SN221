package sn.santesn.api.modules.admin;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

/** L'archivage modifie email et téléphone ; la restauration doit retrouver les valeurs d'origine. */
class AdminArchiveNamingTest {

    @Test
    void restaurationEmailEtTelephone() {
        assertEquals("dr.diop@gmail.com", AdminService.originalEmail("archived+12+1731700000000-dr.diop@gmail.com"));
        assertEquals("+221771234567", AdminService.originalPhone("+221771234567-arch-4-1731700000000"));
        assertEquals("normal@gmail.com", AdminService.originalEmail("normal@gmail.com"));
    }
}
