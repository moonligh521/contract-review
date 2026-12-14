package com.moonligh.contract.api.enums;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class EnumCodesTest {

    @Test
    void shouldResolveStableCode() {
        assertEquals(ContractType.LABOR, ContractType.fromCode(3));
        assertEquals(3, ContractType.LABOR.getCode());
    }

    @Test
    void shouldRejectNullAndUnknown() {
        assertThrows(IllegalArgumentException.class, () -> ContractType.fromCode(null));
        assertThrows(IllegalArgumentException.class, () -> ContractType.fromCode(0));
        assertThrows(IllegalArgumentException.class, () -> ContractType.fromCode(99));
    }

    @Test
    void shouldKeepUniquePositiveCodes() {
        EnumCodes.assertUniqueCodes(ContractType.class);
        EnumCodes.assertUniqueCodes(ReviewStage.class);
        EnumCodes.assertUniqueCodes(RevisionTargetType.class);
        EnumCodes.assertUniqueCodes(FindingKind.class);
    }
}
