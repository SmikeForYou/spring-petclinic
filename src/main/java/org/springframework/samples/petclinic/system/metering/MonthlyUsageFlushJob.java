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

import java.time.YearMonth;
import java.time.ZoneId;

import org.apache.commons.logging.Log;
import org.apache.commons.logging.LogFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Scheduled flush of the monthly distinct-owner count. On the first day of each
 * calendar month (configurable via {@code metering.flush-cron}) the job reads the
 * closed previous month from {@link MeteringOwnerMonthRepository} and submits a single
 * event through {@link BtpDatastreamSender}. The event id is deterministic so that
 * duplicate fires across instances do not double count on the receiving side.
 */
@Component
public class MonthlyUsageFlushJob {

	private static final Log logger = LogFactory.getLog(MonthlyUsageFlushJob.class);

	private final MeteringOwnerMonthRepository repository;

	private final BtpDatastreamSender sender;

	private final MeteringProperties properties;

	public MonthlyUsageFlushJob(MeteringOwnerMonthRepository repository, BtpDatastreamSender sender,
			MeteringProperties properties) {
		this.repository = repository;
		this.sender = sender;
		this.properties = properties;
	}

	@Scheduled(cron = "${metering.flush-cron:0 5 0 1 * *}", zone = "${metering.time-zone:UTC}")
	public void flush() {
		if (!this.properties.isEnabled() || !this.properties.isProduction()) {
			return;
		}
		try {
			ZoneId zone = ZoneId.of(this.properties.getTimeZone());
			YearMonth closed = YearMonth.now(zone).minusMonths(1);
			long value = this.repository.countDistinctOwners(OwnerMonthlyUsageCollector.MEASURE_KEY, closed.toString());
			if (value > 0) {
				this.sender.send(OwnerMonthlyUsageCollector.MEASURE_KEY, closed, value);
			}
			else {
				logger.info("No pet-clinic monthly owner activity recorded for " + closed + "; skipping submission.");
			}
		}
		catch (Throwable t) {
			logger.warn("Monthly pet-clinic usage flush failed", t);
		}
	}

}
