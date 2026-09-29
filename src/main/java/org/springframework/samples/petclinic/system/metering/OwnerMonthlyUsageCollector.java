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

import java.time.Instant;
import java.time.YearMonth;
import java.time.ZoneId;

import org.apache.commons.logging.Log;
import org.apache.commons.logging.LogFactory;
import org.springframework.stereotype.Service;

/**
 * Records a qualifying pet-owner action (owner registration, owner details update, or
 * booking a visit for one of the owner's pets) for the
 * {@code HS_PET_CLINIC_MONTLY_USER_COUNT} measure.
 *
 * <p>
 * The collector persists one row per (measure, calendar month, owner id) in the durable
 * {@link MeteringOwnerMonthRepository}; the monthly distinct count is later computed
 * from that store by {@link MonthlyUsageFlushJob}. Submission to SAP Unified Metering is
 * fire-and-forget: the collector never fails or delays the business request, even if
 * the metering infrastructure is unavailable.
 * </p>
 */
@Service
public class OwnerMonthlyUsageCollector {

	/** Measure key of the monthly distinct-owner-count measurement. */
	public static final String MEASURE_KEY = "HS_PET_CLINIC_MONTLY_USER_COUNT";

	private static final Log logger = LogFactory.getLog(OwnerMonthlyUsageCollector.class);

	private final MeteringOwnerMonthRepository repository;

	private final MeteringProperties properties;

	public OwnerMonthlyUsageCollector(MeteringOwnerMonthRepository repository, MeteringProperties properties) {
		this.repository = repository;
		this.properties = properties;
	}

	/**
	 * Record a qualifying owner action. Safe to call from any request thread; all
	 * exceptions are swallowed so metering never affects the business transaction.
	 * @param ownerId the stable owner id of the acting pet owner; ignored when
	 * {@code null}
	 * @param when the event time used to assign the calendar month; ignored when
	 * {@code null}
	 */
	public void recordOwnerAction(Integer ownerId, Instant when) {
		if (!this.properties.isEnabled() || !this.properties.isProduction()) {
			return;
		}
		if (ownerId == null || when == null) {
			return;
		}
		try {
			ZoneId zone = ZoneId.of(this.properties.getTimeZone());
			YearMonth yearMonth = YearMonth.from(when.atZone(zone));
			this.repository.insertIfAbsent(MEASURE_KEY, yearMonth.toString(), ownerId);
		}
		catch (Throwable t) {
			logger.warn("metering recordOwnerAction failed for ownerId=" + ownerId, t);
		}
	}

}
