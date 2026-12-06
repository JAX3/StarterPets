package com.jax3.starterpets;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class StarterPetsTest {
    @Test
    void idsAreInTheModNamespace() {
        assertEquals("starterpets:example", StarterPets.id("example").toString());
    }
}
