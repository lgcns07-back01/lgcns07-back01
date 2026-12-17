package com.inspirecamp7.techblog.domain.draft.config;

import java.time.Clock;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;

@Configuration(proxyBeanMethods = false)
@EnableScheduling
class DraftPreviewConfig {

	@Bean
	Clock draftPreviewClock() {
		return Clock.systemUTC();
	}
}
