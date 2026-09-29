package com.hamburgueria.validation;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.hamburgueria.web.ApiException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class EmailAddressesTest {

    @ParameterizedTest
    @ValueSource(
            strings = {
                "admin@gmail.com",
                "nome.sobrenome@gmail.com",
                "usuario@empresa.com.br",
                "admin@hamburgueria.local",
                "usuario+teste@gmail.com",
                "usuario@sub.empresa.com.br",
                "  Admin@Gmail.COM "
            })
    void acceptsCommonEmails(String email) {
        assertThat(EmailAddresses.isValid(email)).isTrue();
        assertThat(EmailAddresses.requireValid(email)).isEqualTo(EmailAddresses.normalize(email));
    }

    @ParameterizedTest
    @ValueSource(
            strings = {
                "admin",
                "admin@",
                "@gmail.com",
                "admin@gmail",
                "admin@.com",
                "admin@gmail.",
                "admin..teste@gmail.com",
                ".admin@gmail.com",
                "admin.@gmail.com",
                "admin @gmail.com",
                "admin@gmail .com",
                "admin@ gmail.com"
            })
    void rejectsInvalidEmails(String email) {
        assertThat(EmailAddresses.isValid(email)).isFalse();
        assertThatThrownBy(() -> EmailAddresses.requireValid(email))
                .isInstanceOf(ApiException.class)
                .hasMessage(EmailAddresses.INVALID_MESSAGE)
                .extracting(ex -> ((ApiException) ex).getStatus())
                .isEqualTo(400);
    }

    @Test
    void trimsAndLowercases() {
        assertThat(EmailAddresses.normalize("  Nome.Sobrenome@Empresa.COM.BR "))
                .isEqualTo("nome.sobrenome@empresa.com.br");
        assertThat(EmailAddresses.requireValid("  usuario+teste@Gmail.COM "))
                .isEqualTo("usuario+teste@gmail.com");
    }

    @Test
    void rejectsTooLongEmail() {
        String tooLong = "a".repeat(250) + "@x.com";
        assertThat(tooLong.length()).isGreaterThan(EmailAddresses.MAX_LENGTH);
        assertThat(EmailAddresses.isValid(tooLong)).isFalse();
        assertThatThrownBy(() -> EmailAddresses.requireValid(tooLong))
                .isInstanceOf(ApiException.class)
                .hasMessage(EmailAddresses.TOO_LONG_MESSAGE)
                .extracting(ex -> ((ApiException) ex).getStatus())
                .isEqualTo(400);
    }
}
