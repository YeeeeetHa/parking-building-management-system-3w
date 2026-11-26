package com.parking_service.parking_service.common.web;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Binds request parameters from {@code application/json}, {@code application/x-www-form-urlencoded}
 * (including on {@code PUT}/{@code DELETE}), or query parameters into a DTO record or {@code Map}.
 */
@Target(ElementType.PARAMETER)
@Retention(RetentionPolicy.RUNTIME)
public @interface FlexiblePayload {
}
