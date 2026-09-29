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

import java.io.ByteArrayInputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.nio.charset.StandardCharsets;
import java.security.KeyFactory;
import java.security.KeyStore;
import java.security.PrivateKey;
import java.security.cert.Certificate;
import java.security.cert.CertificateFactory;
import java.security.spec.PKCS8EncodedKeySpec;
import java.time.Instant;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.Base64;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import javax.net.ssl.KeyManagerFactory;
import javax.net.ssl.SSLContext;

import org.apache.commons.logging.Log;
import org.apache.commons.logging.LogFactory;
import org.springframework.http.MediaType;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientResponseException;

/**
 * Fire-and-forget SAP BTP datastream REST sender using mutual TLS. Builds the
 * {@link SSLContext} from the {@link MeteringServiceBinding} PEM material at startup
 * and reuses a single {@link RestClient} for every submission.
 *
 * <p>
 * All failures are logged (status code only) and swallowed so that metering never fails
 * or delays a business request. When the binding is absent the sender logs once and
 * skips every submission.
 * </p>
 */
public class BtpDatastreamSender {

	private static final Log logger = LogFactory.getLog(BtpDatastreamSender.class);

	private static final String EVENT_BATCH_PATH = "/namespaces/metering/datastreams/eventBatch";

	private final MeteringProperties properties;

	private final MeteringServiceBinding binding;

	private final RestClient restClient;

	public BtpDatastreamSender(MeteringProperties properties, MeteringServiceBinding binding) {
		this.properties = properties;
		this.binding = binding;
		this.restClient = buildRestClient(binding);
		if (this.restClient == null) {
			logger.info("SAP Unified Metering sender is disabled: binding is unavailable.");
		}
	}

	private static RestClient buildRestClient(MeteringServiceBinding binding) {
		if (!binding.isAvailable()) {
			return null;
		}
		try {
			SSLContext sslContext = buildSslContext(binding.certificatePem().orElseThrow(),
					binding.privateKeyPem().orElseThrow());
			HttpClient httpClient = HttpClient.newBuilder().sslContext(sslContext).build();
			return RestClient.builder().requestFactory(new JdkClientHttpRequestFactory(httpClient)).build();
		}
		catch (Throwable t) {
			logger.warn("Failed to build mutual-TLS RestClient for SAP Unified Metering; submission is disabled.", t);
			return null;
		}
	}

	private static SSLContext buildSslContext(String certificatePem, String privateKeyPem) throws Exception {
		CertificateFactory certificateFactory = CertificateFactory.getInstance("X.509");
		Collection<? extends Certificate> certs;
		try (ByteArrayInputStream in = new ByteArrayInputStream(certificatePem.getBytes(StandardCharsets.UTF_8))) {
			certs = certificateFactory.generateCertificates(in);
		}
		if (certs.isEmpty()) {
			throw new IllegalStateException("No X.509 certificates found in metering-service binding");
		}
		Certificate[] chain = certs.toArray(new Certificate[0]);

		byte[] keyBytes = decodePrivateKey(privateKeyPem);
		KeyFactory keyFactory = KeyFactory.getInstance("RSA");
		PrivateKey privateKey = keyFactory.generatePrivate(new PKCS8EncodedKeySpec(keyBytes));

		KeyStore keyStore = KeyStore.getInstance("PKCS12");
		keyStore.load(null, new char[0]);
		keyStore.setKeyEntry("metering", privateKey, new char[0], chain);

		KeyManagerFactory keyManagerFactory = KeyManagerFactory.getInstance("SunX509");
		keyManagerFactory.init(keyStore, new char[0]);

		SSLContext sslContext = SSLContext.getInstance("TLS");
		sslContext.init(keyManagerFactory.getKeyManagers(), null, null);
		return sslContext;
	}

	private static byte[] decodePrivateKey(String pem) {
		String stripped = pem.replaceAll("-----BEGIN [^-]+-----", "")
			.replaceAll("-----END [^-]+-----", "")
			.replaceAll("\\s+", "");
		return Base64.getDecoder().decode(stripped);
	}

	/**
	 * Submit one event carrying the aggregated distinct-owner count for the given
	 * calendar month. The event id is deterministic ({@code UUIDv3} of
	 * {@code measureKey|yearMonth}) so retries or concurrent flushes from multiple
	 * instances never double count on the receiving side.
	 * @param measureKey the measure key
	 * @param yearMonth the closed calendar month being reported
	 * @param value the distinct-owner count for that month
	 */
	public void send(String measureKey, YearMonth yearMonth, long value) {
		if (this.restClient == null || !this.binding.isAvailable()) {
			logger.info("Skipping SAP Unified Metering submission for " + measureKey + "/" + yearMonth
					+ ": metering-service binding is not available.");
			return;
		}
		try {
			String endpoint = this.binding.usageIngestionUrl().orElseThrow();
			URI uri = URI.create(trimTrailingSlash(endpoint) + EVENT_BATCH_PATH);
			List<Map<String, Object>> payload = List.of(buildEvent(measureKey, yearMonth, value));
			this.restClient.post()
				.uri(uri)
				.contentType(MediaType.APPLICATION_JSON)
				.body(payload)
				.retrieve()
				.toBodilessEntity();
		}
		catch (RestClientResponseException ex) {
			logger.warn("SAP Unified Metering submission failed for " + measureKey + "/" + yearMonth + " with status "
					+ ex.getStatusCode().value());
		}
		catch (Throwable t) {
			logger.warn("SAP Unified Metering submission failed for " + measureKey + "/" + yearMonth + ": "
					+ t.getClass().getSimpleName());
		}
	}

	private Map<String, Object> buildEvent(String measureKey, YearMonth yearMonth, long value) {
		String deterministicId = UUID
			.nameUUIDFromBytes((measureKey + "|" + yearMonth).getBytes(StandardCharsets.UTF_8))
			.toString();

		Map<String, Object> btp = new LinkedHashMap<>();
		btp.put("environment", this.properties.getEnvironment());
		btp.put("subAccount", this.properties.getSubAccount());

		Map<String, Object> consumer = new LinkedHashMap<>();
		consumer.put("region", this.properties.getRegion());
		consumer.put("btp", btp);

		Map<String, Object> service = new LinkedHashMap<>();
		service.put("id", this.properties.getProductServiceId());

		Map<String, Object> product = new LinkedHashMap<>();
		product.put("service", service);

		Map<String, Object> measure = new LinkedHashMap<>();
		measure.put("id", measureKey);
		measure.put("value", value);

		Map<String, Object> event = new LinkedHashMap<>();
		event.put("id", deterministicId);
		event.put("timestamp", Instant.now().toString());
		event.put("consumer", consumer);
		event.put("product", product);
		event.put("measure", measure);
		return event;
	}

	private static String trimTrailingSlash(String url) {
		return (url.endsWith("/")) ? url.substring(0, url.length() - 1) : url;
	}

	// Kept to document that no personal data (owner ids, emails, IPs, headers) ever
	// leaves the service; payload keys are build locally in this class.
	@SuppressWarnings("unused")
	private static Collection<Object> emptyPayload() {
		return new ArrayList<>();
	}

}
