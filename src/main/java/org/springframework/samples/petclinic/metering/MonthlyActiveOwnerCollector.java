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
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * Records a qualifying action by a pet owner into the durable monthly distinct-owner set.
 *
 * <p>
 * The collector is called from the success paths of the three qualifying boundaries
 * (owner registration, owner update and visit booking). It is idempotent on the
 * (year-month, owner-id) key and never fails or delays the business request: all errors
 * are caught and logged.
 * </p>
 */
@Service
public class MonthlyActiveOwnerCollector {

	private static final Logger logger = LoggerFactory.getLogger(MonthlyActiveOwnerCollector.class);

	private final MonthlyActiveOwnerRepository repository;

	private final MeteringProperties properties;

	private final Clock clock;

	public MonthlyActiveOwnerCollector(MonthlyActiveOwnerRepository repository, MeteringProperties properties,
			Clock clock) {
		this.repository = repository;
		this.properties = properties;
		this.clock = clock;
	}

	/**
	 * Record that the given owner performed a qualifying action in the current calendar
	 * month. No-op when metering is disabled or the owner id is {@code null}.
	 * @param ownerId application-assigned owner identifier
	 */
	public void record(Integer ownerId) {
		if (!this.properties.isProduction()) {
			return;
		}
		if (ownerId == null) {
			return;
		}
		String yearMonth = YearMonth.now(this.clock).toString();
		try {
			recordDistinct(yearMonth, ownerId);
		}
		catch (DataIntegrityViolationException alreadySeen) {
			// Owner already recorded for this month; distinct semantics preserved.
			logger.debug("Owner {} already recorded for {}", ownerId, yearMonth);
		}
		catch (RuntimeException ex) {
			logger.warn("Failed to record monthly active owner {} for {}", ownerId, yearMonth, ex);
		}
	}

	@Transactional(propagation = Propagation.REQUIRES_NEW)
	public void recordDistinct(String yearMonth, Integer ownerId) {
		this.repository.save(new MonthlyActiveOwner(yearMonth, ownerId));
	}

}
