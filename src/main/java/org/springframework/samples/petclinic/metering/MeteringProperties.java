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
package org.springframework.samples.petclinic.metering;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Configuration properties for SAP Unified Metering integration.
 *
 * <p>
 * Keys are documented in {@code application.properties}. The {@link #production} gate
 * controls whether measurements are collected and submitted; it defaults to {@code false}
 * so non-production deployments never submit usage records.
 * </p>
 */
@ConfigurationProperties(prefix = "metering")
public class MeteringProperties {

	/**
	 * When {@code true} the metering collection and submission paths are active.
	 * Deliberately defaults to {@code false} so missing configuration leaves collection
	 * disabled; the production deployment must explicitly set
	 * {@code metering.production=true}.
	 */
	private boolean production = false;

	/**
	 * Time zone used to assign events to a calendar month. Defaults to {@code UTC}.
	 */
	private String timeZone = "UTC";

	/**
	 * BTP consumer region (for example {@code eu10}). Supplied by deployment
	 * configuration.
	 */
	private String region = "";

	/**
	 * BTP environment identifier for the consumer (for example {@code cloudfoundry}).
	 */
	private String environment = "";

	/**
	 * BTP sub-account id of the consumer.
	 */
	private String subAccount = "";

	/**
	 * Service id reported in the event payload under {@code product.service.id}.
	 */
	private String serviceId = "petclinic";

	/**
	 * Cron expression driving {@link MonthlyActiveOwnerFlushJob}. Defaults to every 15
	 * minutes which is compatible with a deterministic per-window event id.
	 */
	private String flushCron = "0 */15 * * * *";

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

	public String getFlushCron() {
		return this.flushCron;
	}

	public void setFlushCron(String flushCron) {
		this.flushCron = flushCron;
	}

}
