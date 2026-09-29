/*
 * Copyright 2012-2025 the original author or authors.
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *      https://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package org.springframework.samples.petclinic.system.metering;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;

/**
 * Wires together the SAP Unified Metering infrastructure for the Pet Clinic monthly
 * owner-count measurement. Discovered by the existing component scan rooted at
 * {@code org.springframework.samples.petclinic}.
 *
 * <p>
 * Enables scheduling (for {@link MonthlyUsageFlushJob}) and binds
 * {@link MeteringProperties}. The {@link MeteringServiceBinding} and
 * {@link BtpDatastreamSender} beans are declared explicitly so the sender is
 * initialised at startup and the binding is parsed only once.
 * </p>
 */
@Configuration(proxyBeanMethods = false)
@EnableScheduling
@EnableConfigurationProperties(MeteringProperties.class)
public class MeteringConfiguration {

	@Bean
	public MeteringServiceBinding meteringServiceBinding() {
		return new MeteringServiceBinding();
	}

	@Bean
	public BtpDatastreamSender btpDatastreamSender(MeteringProperties properties, MeteringServiceBinding binding) {
		return new BtpDatastreamSender(properties, binding);
	}

}
