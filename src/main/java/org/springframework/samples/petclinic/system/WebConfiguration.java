package org.springframework.samples.petclinic.system;

import java.time.Clock;
import java.time.DateTimeException;
import java.time.ZoneId;
import java.util.Locale;
import java.util.concurrent.Executor;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.task.TaskExecutor;
import org.springframework.samples.petclinic.metering.MeteringProperties;
import org.springframework.scheduling.annotation.EnableAsync;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;
import org.springframework.web.servlet.LocaleResolver;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;
import org.springframework.web.servlet.i18n.LocaleChangeInterceptor;
import org.springframework.web.servlet.i18n.SessionLocaleResolver;

/**
 * Configures internationalization (i18n) support and the metering infrastructure's
 * lifecycle (scheduled flush, async submission, a {@link Clock} that honours the
 * configured metering time zone, and the executor used by the Unified Metering sender).
 *
 * <p>
 * The metering {@link org.springframework.stereotype.Service} / {@code @Component}
 * beans themselves are discovered by the {@code @SpringBootApplication} component
 * scan; this class only enables the surrounding lifecycle and binds
 * {@link MeteringProperties}.
 * </p>
 *
 * @author Anuj Ashok Potdar
 */
@Configuration
@EnableScheduling
@EnableAsync
@EnableConfigurationProperties(MeteringProperties.class)
@SuppressWarnings("unused")
public class WebConfiguration implements WebMvcConfigurer {

	/**
	 * Uses session storage to remember the user’s language setting across requests.
	 * Defaults to English if nothing is specified.
	 * @return session-based {@link LocaleResolver}
	 */
	@Bean
	public LocaleResolver localeResolver() {
		SessionLocaleResolver resolver = new SessionLocaleResolver();
		resolver.setDefaultLocale(Locale.ENGLISH);
		return resolver;
	}

	/**
	 * Allows the app to switch languages using a URL parameter like
	 * <code>?lang=es</code>.
	 * @return a {@link LocaleChangeInterceptor} that handles the change
	 */
	@Bean
	public LocaleChangeInterceptor localeChangeInterceptor() {
		LocaleChangeInterceptor interceptor = new LocaleChangeInterceptor();
		interceptor.setParamName("lang");
		return interceptor;
	}

	/**
	 * Registers the locale change interceptor so it can run on each request.
	 * @param registry where interceptors are added
	 */
	@Override
	public void addInterceptors(InterceptorRegistry registry) {
		registry.addInterceptor(localeChangeInterceptor());
	}

	/**
	 * {@link Clock} used by the metering collector and flush job to assign events to a
	 * calendar month. The zone comes from {@code metering.time-zone} (default UTC); an
	 * unparsable value falls back to UTC so misconfiguration never crashes startup.
	 * @param properties metering configuration
	 * @return a system clock in the configured time zone
	 */
	@Bean
	public Clock clock(MeteringProperties properties) {
		try {
			return Clock.system(ZoneId.of(properties.getTimeZone()));
		}
		catch (DateTimeException ex) {
			return Clock.systemUTC();
		}
	}

	/**
	 * Bounded executor used by the Unified Metering sender to perform fire-and-forget
	 * submissions off the request thread.
	 * @return a small pool sized for outbound metering calls
	 */
	@Bean(name = "meteringExecutor")
	public Executor meteringExecutor() {
		ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
		executor.setCorePoolSize(1);
		executor.setMaxPoolSize(2);
		executor.setQueueCapacity(50);
		executor.setThreadNamePrefix("metering-");
		executor.setDaemon(true);
		executor.initialize();
		return executor;
	}

	/**
	 * Expose the metering executor as a {@link TaskExecutor} for Spring Async support.
	 * @param meteringExecutor the bounded metering pool
	 * @return a {@link TaskExecutor} view over the metering pool
	 */
	@Bean
	public TaskExecutor meteringTaskExecutor(Executor meteringExecutor) {
		return (TaskExecutor) meteringExecutor;
	}

}
