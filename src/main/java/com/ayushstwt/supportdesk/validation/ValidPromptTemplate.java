package com.ayushstwt.supportdesk.validation;

import jakarta.validation.Constraint;
import jakarta.validation.Payload;
import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

@Documented
@Constraint(validatedBy = PromptTemplateValidator.class)
@Target({ElementType.FIELD, ElementType.PARAMETER, ElementType.RECORD_COMPONENT})
@Retention(RetentionPolicy.RUNTIME)
public @interface ValidPromptTemplate {

    String message() default "may only use the variables businessName, tone, language, rules and knowledge (once) in curly braces";

    Class<?>[] groups() default {};

    Class<? extends Payload>[] payload() default {};
}
