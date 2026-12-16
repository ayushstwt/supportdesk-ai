package com.ayushstwt.supportdesk.validation;

import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;
import java.util.regex.Pattern;

public class PromptTemplateValidator implements ConstraintValidator<ValidPromptTemplate, String> {

    private static final Pattern ALLOWED_VARIABLE = Pattern.compile("\\{(businessName|tone|language|rules|knowledge)}");
    private static final String KNOWLEDGE_VARIABLE = "{knowledge}";

    @Override
    public boolean isValid(String template, ConstraintValidatorContext context) {
        if (template == null) {
            return true;
        }
        // The knowledge block is large, so it may be placed only once
        if (template.indexOf(KNOWLEDGE_VARIABLE) != template.lastIndexOf(KNOWLEDGE_VARIABLE)) {
            return false;
        }
        // Once the known variables are removed, any remaining '{' is stray or an unknown expression
        return ALLOWED_VARIABLE.matcher(template).replaceAll("").indexOf('{') < 0;
    }
}
