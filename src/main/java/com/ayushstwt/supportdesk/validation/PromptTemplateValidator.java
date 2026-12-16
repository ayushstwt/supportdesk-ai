package com.ayushstwt.supportdesk.validation;

import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;
import java.util.regex.Pattern;

public class PromptTemplateValidator implements ConstraintValidator<ValidPromptTemplate, String> {

    private static final Pattern ALLOWED_VARIABLE = Pattern.compile("\\{(businessName|tone|language|rules)}");

    @Override
    public boolean isValid(String template, ConstraintValidatorContext context) {
        if (template == null) {
            return true;
        }
        // Once the known variables are removed, any remaining '{' is stray or an unknown expression
        return ALLOWED_VARIABLE.matcher(template).replaceAll("").indexOf('{') < 0;
    }
}
