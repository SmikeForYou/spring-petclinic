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

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/**
 * Spring Data JPA repository for the durable per-month owner deduplication store.
 */
public interface MeteringOwnerMonthRepository extends JpaRepository<MeteringOwnerMonth, Long> {

	/**
	 * Idempotent insert of a (measureKey, yearMonth, ownerId) tuple. Relies on the unique
	 * constraint of {@link MeteringOwnerMonth} so that repeated actions by the same owner
	 * within the same calendar month collapse into a single row even under concurrent
	 * requests and across multiple application instances.
	 * @param measureKey the measure key
	 * @param yearMonth the calendar month in {@code YYYY-MM} form
	 * @param ownerId the stable owner id of the acting pet owner
	 */
	default void insertIfAbsent(String measureKey, String yearMonth, Integer ownerId) {
		try {
			save(new MeteringOwnerMonth(measureKey, yearMonth, ownerId, Instant.now()));
		}
		catch (DataIntegrityViolationException ignored) {
			// expected on concurrent duplicate within the same (measure, month, owner)
		}
	}

	/**
	 * Count the distinct owner ids recorded for the given measure and calendar month.
	 * @param measureKey the measure key
	 * @param yearMonth the calendar month in {@code YYYY-MM} form
	 * @return the distinct owner count for that measure/month
	 */
	@Query("select count(distinct m.ownerId) from MeteringOwnerMonth m where m.measureKey = :mk and m.yearMonth = :ym")
	long countDistinctOwners(@Param("mk") String measureKey, @Param("ym") String yearMonth);

}
