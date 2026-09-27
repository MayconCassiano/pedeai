package com.hamburgueria.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.hamburgueria.web.ApiException;
import org.junit.jupiter.api.Test;

class WhatsAppE164Test {

    @Test
    void normalizesLocalBrazilianNumberToCountryCode55() {
        assertThat(WhatsAppE164.requireValid("8199981042")).isEqualTo("558199981042");
        assertThat(WhatsAppE164.requireValid("558199981042")).isEqualTo("558199981042");
        assertThat(WhatsAppE164.requireValid("+55 81 99981-042")).isEqualTo("558199981042");
        assertThat(WhatsAppE164.requireValid("(81) 99981-042")).isEqualTo("558199981042");
    }

    @Test
    void keepsCountryCodeAndStripsMaskCharacters() {
        assertThat(WhatsAppE164.requireValid("5511999999999")).isEqualTo("5511999999999");
        assertThat(WhatsAppE164.digitsOnly("+55 81 99981 042")).isEqualTo("558199981042");
        assertThat(WhatsAppE164.digitsOnly("(81) 99981-042")).isEqualTo("8199981042");
    }

    @Test
    void rejectsInvalidStoreWhatsApp() {
        assertThatThrownBy(() -> WhatsAppE164.requireValid(""))
                .isInstanceOf(ApiException.class);
        assertThatThrownBy(() -> WhatsAppE164.requireValid("123"))
                .isInstanceOf(ApiException.class);
    }

    @Test
    void customerPhoneRequiresDddAndNineDigitMobile() {
        assertThat(WhatsAppE164.requireCustomerPhone("81999981042")).isEqualTo("5581999981042");
        assertThat(WhatsAppE164.requireCustomerPhone("5581999981042")).isEqualTo("5581999981042");
        assertThat(WhatsAppE164.requireCustomerPhone("+55 (81) 99998-1042")).isEqualTo("5581999981042");
        assertThat(WhatsAppE164.requireCustomerPhone("(81) 99998-1042")).isEqualTo("5581999981042");
        assertThatThrownBy(() -> WhatsAppE164.requireCustomerPhone("8199981042"))
                .isInstanceOf(ApiException.class)
                .hasMessageContaining("Telefone inválido");
        assertThatThrownBy(() -> WhatsAppE164.requireCustomerPhone("abc123"))
                .isInstanceOf(ApiException.class);
    }

    @Test
    void formatsStoredE164ForHumanReadableMessage() {
        assertThat(WhatsAppE164.formatForDisplay("5581999981042")).isEqualTo("(81) 99998-1042");
        assertThat(WhatsAppE164.formatForDisplay("558199981042")).isEqualTo("(81) 9998-1042");
    }

    @Test
    void repairPrepends55ToExistingLocalBrazilianNumbers() {
        assertThat(WhatsAppE164.repairExisting("8199981042")).isEqualTo("558199981042");
        assertThat(WhatsAppE164.repairExisting("558199981042")).isEqualTo("558199981042");
    }
}
