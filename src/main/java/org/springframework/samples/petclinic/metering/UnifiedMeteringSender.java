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

import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.concurrent.Executor;
import java.util.concurrent.atomic.AtomicBoolean;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Component;

/**
 * Fire-and-forget sender that submits a single usage record per closed window to the SAP
 * Unified Metering BTP datastream REST ingestion endpoint using mutual TLS.
 *
 * <p>
 * The sender submits only what the contract defines: the aggregated distinct count for a
 * calendar month, using a deterministic per-window event id so retries do not double
 * count. Missing credentials, binding or a disabled production flag cause submission to
 * be skipped silently (logged once).
 * </p>
 */
@Component
public class UnifiedMeteringSender {

	private static final Logger logger = LoggerFactory.getLogger(UnifiedMeteringSender.class);

	private static final String MEASURE_KEY = "HS_PET_CLINIC_MONTLY_USER_COUNT";

	private final MeteringServiceBinding binding;

	private final MeteringProperties properties;

	private final Executor executor;

	private final AtomicBoolean unavailableLogged = new AtomicBoolean(false);

	public UnifiedMeteringSender(MeteringServiceBinding binding, MeteringProperties properties,
			@Qualifier("meteringExecutor") Executor executor) {
		this.binding = binding;
		this.properties = properties;
		this.executor = executor;
	}

	/**
	 * Submit a distinct-count value for a calendar month.
	 * @param yearMonth {@code YYYY-MM} key the value is aggregated over
	 * @param value distinct owner count for the month
	 */
	public void submit(String yearMonth, long value) {
		if (!this.properties.isProduction()) {
			return;
		}
		if (!this.binding.isAvailable()) {
			if (this.unavailableLogged.compareAndSet(false, true)) {
				logger.info("metering-service binding unavailable; skipping SAP Unified Metering submission.");
			}
			return;
		}
		this.executor.execute(() -> doSubmit(yearMonth, value));
	}

	private void doSubmit(String yearMonth, long value) {
		try {
			String endpoint = this.binding.getUsageIngestionUrl().orElseThrow();
			String url = endpoint.replaceAll("/+$", "") + "/namespaces/metering/datastreams/eventBatch";
			String body = buildPayload(yearMonth, value);
			HttpClient client = HttpClient.newBuilder().sslContext(this.binding.getSslContext().orElseThrow()).build();
			HttpRequest request = HttpRequest.newBuilder()
				.uri(URI.create(url))
				.header("Content-Type", "application/json")
				.POST(HttpRequest.BodyPublishers.ofString(body, StandardCharsets.UTF_8))
				.build();
			HttpResponse<Void> response = client.send(request, HttpResponse.BodyHandlers.discarding());
			int status = response.statusCode();
			if (status >= 200 && status < 300) {
				logger.debug("Submitted {} for {} (status {})", MEASURE_KEY, yearMonth, status);
			}
			else {
				logger.warn("SAP Unified Metering submission for {} returned status {}", yearMonth, status);
			}
		}
		catch (Exception ex) {
			logger.warn("SAP Unified Metering submission for {} failed: {}", yearMonth, ex.getClass().getSimpleName());
		}
	}

	String buildPayload(String yearMonth, long value) {
		String eventId = deterministicEventId(yearMonth, value);
		String timestamp = Instant.now().toString();
		StringBuilder sb = new StringBuilder(256);
		sb.append('[').append('{');
		appendField(sb, "id", eventId).append(',');
		appendField(sb, "timestamp", timestamp).append(',');
		sb.append("\"consumer\":{");
		appendField(sb, "region", nullSafe(this.properties.getRegion())).append(',');
		sb.append("\"btp\":{");
		appendField(sb, "environment", nullSafe(this.properties.getEnvironment())).append(',');
		appendField(sb, "subAccount", nullSafe(this.properties.getSubAccount()));
		sb.append('}').append('}').append(',');
		sb.append("\"product\":{\"service\":{");
		appendField(sb, "id", nullSafe(this.properties.getServiceId()));
		sb.append("}},");
		sb.append("\"measure\":{");
		appendField(sb, "id", MEASURE_KEY).append(',');
		sb.append("\"value\":").append(value);
		sb.append('}');
		sb.append('}').append(']');
		return sb.toString();
	}

	private static StringBuilder appendField(StringBuilder sb, String name, String value) {
		sb.append('"').append(name).append("\":\"").append(escape(value)).append('"');
		return sb;
	}

	private static String escape(String s) {
		return s.replace("\\", "\\\\").replace("\"", "\\\"");
	}

	private static String nullSafe(String s) {
		return s == null ? "" : s;
	}

	static String deterministicEventId(String yearMonth, long value) {
		try {
			java.security.MessageDigest md = java.security.MessageDigest.getInstance("SHA-256");
			byte[] digest = md.digest((MEASURE_KEY + "|" + yearMonth + "|" + value).getBytes(StandardCharsets.UTF_8));
			StringBuilder hex = new StringBuilder(32);
			for (int i = 0; i < 16; i++) {
				hex.append(String.format("%02x", digest[i]));
			}
			// Format as a UUID-shaped string so downstream systems accept it.
			hex.insert(20, '-');
			hex.insert(16, '-');
			hex.insert(12, '-');
			hex.insert(8, '-');
			return hex.toString();
		}
		catch (Exception ex) {
			return MEASURE_KEY + "-" + yearMonth + "-" + value;
		}
	}

}
