package ru.recoin.api.mods.zakoopt.feature;

import ru.recoin.api.mods.zakoopt.bench.BenchView;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

@Retention(RetentionPolicy.RUNTIME)
@Target(ElementType.TYPE)
public @interface FeatureData {
	String key();

	FeatureGroup group();

	boolean visual() default false;

	boolean enabled() default true;

	String config() default "";

	String[] mixins() default {};

	BenchView bench() default BenchView.NONE;
}
