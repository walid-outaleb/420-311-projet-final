package com.transit.settings;

import org.junit.jupiter.api.Test;

import java.util.Properties;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Tests unitaires du paquetage {@code settings} (Partie D — Walid Outaleb). */
class KeysValidationTest {

    @Test
    void invalidNumberAndBlankKeyAreRejectedWithTheKeyName() {
        Properties props = new Properties();
        props.setProperty("fleet.busCapacity", "abc");
        props.setProperty("customers.terminusShare", "pas-un-decimal");
        props.setProperty("engine.ticksPerSecond", "   ");

        Keys keys = new Keys(props);

        IllegalArgumentException badInt = assertThrows(IllegalArgumentException.class,
                () -> keys.integer("fleet.busCapacity", 1, 100));
        assertTrue(badInt.getMessage().contains("fleet.busCapacity"), badInt.getMessage());

        IllegalArgumentException badDec = assertThrows(IllegalArgumentException.class,
                () -> keys.decimal("customers.terminusShare", 0, 1));
        assertTrue(badDec.getMessage().contains("customers.terminusShare"), badDec.getMessage());

        // Cas limite : valeur composée uniquement d'espaces traitée comme clé manquante
        IllegalArgumentException blank = assertThrows(IllegalArgumentException.class,
                () -> keys.integer("engine.ticksPerSecond", 1, 200));
        assertTrue(blank.getMessage().contains("engine.ticksPerSecond"), blank.getMessage());
    }
}
