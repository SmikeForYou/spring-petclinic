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

import java.util.Iterator;
import java.util.Optional;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

import org.apache.commons.logging.Log;
import org.apache.commons.logging.LogFactory;

/**
 * Parses the SAP BTP {@code metering-service} binding from the {@code VCAP_SERVICES}
 * environment variable at construction and exposes the pieces needed to submit usage
 * events over mutual TLS: the usage ingestion endpoint and the client certificate / key
 * PEMs.
 *
 * <p>
 * When the binding is absent (typical local, test or non-BTP deployment) all accessors
 * return {@link Optional#empty()} and {@link #isAvailable()} returns {@code false};
 * {@link BtpDatastreamSender} then logs and skips submission.
 * </p>
 */
public class MeteringServiceBinding {

	private static final Log logger = LogFactory.getLog(MeteringServiceBinding.class);

	private static final String SERVICE_NAME = "metering-service";

	private final Optional<String> usageIngestionUrl;

	private final Optional<String> certificatePem;

	private final Optional<String> privateKeyPem;

	public MeteringServiceBinding() {
		this(System.getenv("VCAP_SERVICES"));
	}

	MeteringServiceBinding(String vcapServices) {
		Optional<String> url = Optional.empty();
		Optional<String> cert = Optional.empty();
		Optional<String> key = Optional.empty();
		if (vcapServices == null || vcapServices.isBlank()) {
			logger.info("VCAP_SERVICES not set; SAP Unified Metering submission is disabled.");
		}
		else {
			try {
				ObjectMapper mapper = new ObjectMapper();
				JsonNode root = mapper.readTree(vcapServices);
				JsonNode service = findService(root);
				if (service == null || service.isMissingNode()) {
					logger.info("No '" + SERVICE_NAME
							+ "' entry in VCAP_SERVICES; SAP Unified Metering submission is disabled.");
				}
				else {
					JsonNode credentials = service.path("credentials");
					cert = readPem(credentials.path("certificate"));
					key = readPem(credentials.path("key"));
					JsonNode endpoints = credentials.path("endpoints");
					JsonNode ingestion = endpoints.path("usageIngestion");
					if (ingestion.isTextual() && !ingestion.asText().isBlank()) {
						url = Optional.of(ingestion.asText());
					}
					if (url.isEmpty() || cert.isEmpty() || key.isEmpty()) {
						logger.info("'" + SERVICE_NAME
								+ "' binding is incomplete; SAP Unified Metering submission is disabled.");
					}
				}
			}
			catch (Throwable t) {
				logger.warn("Failed to parse VCAP_SERVICES for '" + SERVICE_NAME
						+ "'; SAP Unified Metering submission is disabled.", t);
			}
		}
		this.usageIngestionUrl = url;
		this.certificatePem = cert;
		this.privateKeyPem = key;
	}

	private static JsonNode findService(JsonNode root) {
		JsonNode named = root.path(SERVICE_NAME);
		if (named.isArray() && named.size() > 0) {
			return named.get(0);
		}
		// Fall back to scanning all service groups for a matching label/name.
		Iterator<JsonNode> groups = root.elements();
		while (groups.hasNext()) {
			JsonNode group = groups.next();
			if (!group.isArray()) {
				continue;
			}
			for (JsonNode entry : group) {
				String label = entry.path("label").asText("");
				String name = entry.path("name").asText("");
				if (SERVICE_NAME.equals(label) || SERVICE_NAME.equals(name)) {
					return entry;
				}
			}
		}
		return null;
	}

	private static Optional<String> readPem(JsonNode node) {
		if (node == null || !node.isTextual()) {
			return Optional.empty();
		}
		String text = node.asText();
		if (text.isBlank()) {
			return Optional.empty();
		}
		// VCAP often serialises PEM blocks with literal \n escapes.
		return Optional.of(text.replace("\\n", "\n"));
	}

	public Optional<String> usageIngestionUrl() {
		return this.usageIngestionUrl;
	}

	public Optional<String> certificatePem() {
		return this.certificatePem;
	}

	public Optional<String> privateKeyPem() {
		return this.privateKeyPem;
	}

	public boolean isAvailable() {
		return this.usageIngestionUrl.isPresent() && this.certificatePem.isPresent() && this.privateKeyPem.isPresent();
	}

}
