package sn.santesn.api.common;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

class PhonesTest {

    @Test
    void numerosValides() {
        assertTrue(Phones.isValid("+221771234567"));
        assertTrue(Phones.isValid("77 123 45 67"));
        assertTrue(Phones.isValid("221331234567"));
    }

    @Test
    void numerosInvalides() {
        assertFalse(Phones.isValid("0612345678"));
        assertFalse(Phones.isValid("+22177123"));
        assertFalse(Phones.isValid(null));
    }

    @Test
    void formatage() {
        assertEquals("+221771234567", Phones.format("77 123 45 67"));
        assertEquals("+221771234567", Phones.format("221771234567"));
        assertEquals("+221771234567", Phones.format("+221 77 123 45 67"));
    }
}
