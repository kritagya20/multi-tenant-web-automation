package com.web.automation.core.annotation;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Facts about one test method. {@link #id()} is the test id, always a constant of the app's test-id file
 * (for example {@code AcmeShopTestIds.LOGIN_UI_001} = {@code "ACME-SHOP-LOGIN-UI-001"}); reports use it as the test's key.
 * The framework does not check its value: the test-case sheet is the register.
 */
@Retention(RetentionPolicy.RUNTIME)
@Target({ElementType.METHOD, ElementType.TYPE})
public @interface TestInfo {
    String id() default "";
    String description() default ""; // one-line summary of what the test verifies
    String module() default "";   // login, dashboard, settings
    String type() default "";     // Positive, Negative
    String severity() default ""; // Blocker, Critical, High, Medium, Low
    String category() default ""; // Smoke, Sanity, Regression
    String[] roles() default {};
    String[] tags() default {};   // custom
}