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

import java.time.Clock;
import java.time.YearMonth;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Reads the current month's distinct-owner count from the durable store and submits it to
 * SAP Unified Metering. The flush is scheduled: each tick rewrites the per-window value
 * using a deterministic event id so retries do not double count.
 */
@Component
public class MonthlyActiveOwnerFlushJob {

	private static final Logger logger = LoggerFactory.getLogger(MonthlyActiveOwnerFlushJob.class);

	private final MonthlyActiveOwnerRepository repository;

	private final UnifiedMeteringSender sender;

	private final MeteringProperties properties;

	private final Clock clock;

	public MonthlyActiveOwnerFlushJob(MonthlyActiveOwnerRepository repository, UnifiedMeteringSender sender,
			MeteringProperties properties, Clock clock) {
		this.repository = repository;
		this.sender = sender;
		this.properties = properties;
		this.clock = clock;
	}

	@Scheduled(cron = "${metering.flush-cron:0 */15 * * * *}")
	public void flush() {
		if (!this.properties.isProduction()) {
			return;
		}
		try {
			String yearMonth = YearMonth.now(this.clock).toString();
			long count = this.repository.countByYearMonth(yearMonth);
			this.sender.submit(yearMonth, count);
		}
		catch (RuntimeException ex) {
			logger.warn("Flush of monthly active owner count failed", ex);
		}
	}

}
