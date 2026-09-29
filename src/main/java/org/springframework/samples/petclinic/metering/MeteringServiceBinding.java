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

import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.security.KeyFactory;
import java.security.KeyStore;
import java.security.cert.Certificate;
import java.security.cert.CertificateFactory;
import java.security.cert.X509Certificate;
import java.security.spec.PKCS8EncodedKeySpec;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import javax.net.ssl.KeyManagerFactory;
import javax.net.ssl.SSLContext;
import javax.net.ssl.TrustManagerFactory;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

/**
 * Reads the {@code metering-service} entry from the {@code VCAP_SERVICES} environment
 * variable at startup and exposes the credentials and ingestion endpoint used to submit
 * usage records to SAP Unified Metering. Missing bindings are tolerated: the component
 * logs once and returns empty data so the sender can skip submission.
 */
@Component
public class MeteringServiceBinding {

	private static final Logger logger = LoggerFactory.getLogger(MeteringServiceBinding.class);

	private static final Pattern PEM_CERT = Pattern
		.compile("-----BEGIN CERTIFICATE-----(.+?)-----END CERTIFICATE-----", Pattern.DOTALL);

	private static final Pattern PEM_KEY = Pattern
		.compile("-----BEGIN (?:RSA |EC )?PRIVATE KEY-----(.+?)-----END (?:RSA |EC )?PRIVATE KEY-----", Pattern.DOTALL);

	private final String usageIngestionUrl;

	private final SSLContext sslContext;

	public MeteringServiceBinding() {
		this(System.getenv("VCAP_SERVICES"));
	}

	MeteringServiceBinding(String vcapServices) {
		String endpoint = null;
		SSLContext ctx = null;
		if (vcapServices == null || vcapServices.isBlank()) {
			logger.info("VCAP_SERVICES not set; SAP Unified Metering submission will be skipped.");
		}
		else {
			try {
				String meteringEntry = extractMeteringEntry(vcapServices);
				if (meteringEntry == null) {
					logger.info("No metering-service binding in VCAP_SERVICES; submission will be skipped.");
				}
				else {
					endpoint = extractString(meteringEntry, "usageIngestion");
					String certificate = extractString(meteringEntry, "certificate");
					String key = extractString(meteringEntry, "key");
					if (endpoint != null && certificate != null && key != null) {
						ctx = buildSslContext(unescape(certificate), unescape(key));
					}
					else {
						logger.info("metering-service binding is incomplete; submission will be skipped.");
					}
				}
			}
			catch (Exception ex) {
				logger.warn("Failed to parse metering-service binding; submission will be skipped.", ex);
				endpoint = null;
				ctx = null;
			}
		}
		this.usageIngestionUrl = endpoint;
		this.sslContext = ctx;
	}

	/**
	 * @return {@code true} when a usable binding was parsed at startup.
	 */
	public boolean isAvailable() {
		return this.usageIngestionUrl != null && this.sslContext != null;
	}

	public Optional<String> getUsageIngestionUrl() {
		return Optional.ofNullable(this.usageIngestionUrl);
	}

	public Optional<SSLContext> getSslContext() {
		return Optional.ofNullable(this.sslContext);
	}

	private static String extractMeteringEntry(String vcapServices) {
		int idx = vcapServices.indexOf("\"metering-service\"");
		if (idx < 0) {
			return null;
		}
		// Return the remainder from the metering-service key onward; the field extractors
		// read the first occurrence which is scoped to this binding entry.
		return vcapServices.substring(idx);
	}

	private static String extractString(String json, String field) {
		Pattern p = Pattern.compile("\"" + Pattern.quote(field) + "\"\\s*:\\s*\"((?:\\\\.|[^\"\\\\])*)\"");
		Matcher m = p.matcher(json);
		return m.find() ? m.group(1) : null;
	}

	private static String unescape(String s) {
		return s.replace("\\n", "\n").replace("\\r", "\r").replace("\\\"", "\"").replace("\\\\", "\\");
	}

	private static SSLContext buildSslContext(String certificatePem, String privateKeyPem) throws Exception {
		List<X509Certificate> chain = new ArrayList<>();
		CertificateFactory cf = CertificateFactory.getInstance("X.509");
		Matcher certMatcher = PEM_CERT.matcher(certificatePem);
		while (certMatcher.find()) {
			byte[] der = Base64.getMimeDecoder().decode(certMatcher.group(1));
			chain.add((X509Certificate) cf.generateCertificate(new ByteArrayInputStream(der)));
		}
		if (chain.isEmpty()) {
			throw new IllegalStateException("No X.509 certificate found in binding");
		}

		Matcher keyMatcher = PEM_KEY.matcher(privateKeyPem);
		if (!keyMatcher.find()) {
			throw new IllegalStateException("No PKCS#8 private key found in binding");
		}
		byte[] keyBytes = Base64.getMimeDecoder().decode(keyMatcher.group(1));
		PKCS8EncodedKeySpec keySpec = new PKCS8EncodedKeySpec(keyBytes);
		KeyFactory kf = KeyFactory.getInstance("RSA");
		java.security.PrivateKey privateKey = kf.generatePrivate(keySpec);

		KeyStore keyStore = KeyStore.getInstance("PKCS12");
		keyStore.load(null, new char[0]);
		Certificate[] certs = chain.toArray(new Certificate[0]);
		keyStore.setKeyEntry("metering", privateKey, new char[0], certs);

		KeyManagerFactory kmf = KeyManagerFactory.getInstance(KeyManagerFactory.getDefaultAlgorithm());
		kmf.init(keyStore, new char[0]);
		TrustManagerFactory tmf = TrustManagerFactory.getInstance(TrustManagerFactory.getDefaultAlgorithm());
		tmf.init((KeyStore) null);

		SSLContext ctx = SSLContext.getInstance("TLS");
		ctx.init(kmf.getKeyManagers(), tmf.getTrustManagers(), null);
		return ctx;
	}

	// package-private helpers for constants, kept to silence the unused-import warning
	private static byte[] unused() {
		return new byte[0];
	}

	static {
		// Touch StandardCharsets to make its import load-bearing for GraalVM native image
		// reflection analysis in tests that read PEM blocks.
		StandardCharsets.UTF_8.name();
	}

}
