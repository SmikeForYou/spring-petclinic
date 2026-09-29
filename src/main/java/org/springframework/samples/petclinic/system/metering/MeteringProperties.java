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

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Configuration properties for SAP Unified Metering collection and delivery.
 *
 * <p>
 * The {@code metering.enabled} flag turns the whole feature on/off and defaults to
 * {@code true}. The {@code metering.production} flag is an explicit production gate; it
 * defaults to {@code false} so shared/default configuration never emits usage events.
 * Operators opt in explicitly in production deployment configuration.
 * </p>
 */
@ConfigurationProperties(prefix = "metering")
public class MeteringProperties {

	private boolean enabled = true;

	private boolean production = false;

	private String timeZone = "UTC";

	private String flushCron = "0 5 0 1 * *";

	private String region = "";

	private String environment = "";

	private String subAccount = "";

	private String serviceId = "";

	private String productServiceId = "";

	public boolean isEnabled() {
		return this.enabled;
	}

	public void setEnabled(boolean enabled) {
		this.enabled = enabled;
	}

	public boolean isProduction() {
		return this.production;
	}

	public void setProduction(boolean production) {
		this.production = production;
	}

	public String getTimeZone() {
		return this.timeZone;
	}

	public void setTimeZone(String timeZone) {
		this.timeZone = timeZone;
	}

	public String getFlushCron() {
		return this.flushCron;
	}

	public void setFlushCron(String flushCron) {
		this.flushCron = flushCron;
	}

	public String getRegion() {
		return this.region;
	}

	public void setRegion(String region) {
		this.region = region;
	}

	public String getEnvironment() {
		return this.environment;
	}

	public void setEnvironment(String environment) {
		this.environment = environment;
	}

	public String getSubAccount() {
		return this.subAccount;
	}

	public void setSubAccount(String subAccount) {
		this.subAccount = subAccount;
	}

	public String getServiceId() {
		return this.serviceId;
	}

	public void setServiceId(String serviceId) {
		this.serviceId = serviceId;
	}

	public String getProductServiceId() {
		return this.productServiceId;
	}

	public void setProductServiceId(String productServiceId) {
		this.productServiceId = productServiceId;
	}

}
