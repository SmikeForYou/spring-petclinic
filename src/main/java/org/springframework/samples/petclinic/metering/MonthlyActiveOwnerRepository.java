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

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.samples.petclinic.metering.MonthlyActiveOwner.MonthlyActiveOwnerId;

/**
 * Spring Data access to the durable per-month distinct owner set used by
 * {@link MonthlyActiveOwnerCollector} and {@link MonthlyActiveOwnerFlushJob}.
 */
public interface MonthlyActiveOwnerRepository extends JpaRepository<MonthlyActiveOwner, MonthlyActiveOwnerId> {

	/**
	 * @param yearMonth calendar-month key formatted as {@code YYYY-MM}
	 * @return number of distinct owner ids recorded for that month
	 */
	@Query("select count(m) from MonthlyActiveOwner m where m.id.yearMonth = :ym")
	long countByYearMonth(@Param("ym") String yearMonth);

}
