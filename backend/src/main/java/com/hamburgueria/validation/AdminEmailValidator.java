package com.hamburgueria.validation;

import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;

public class AdminEmailValidator implements ConstraintValidator<AdminEmail, String> {

    @Override
    public boolean isValid(String value, ConstraintValidatorContext context) {
        return EmailAddresses.isValid(value);
    }
}
