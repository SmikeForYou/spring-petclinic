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

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;

/**
 * Durable per-(measure, calendar month, owner) record used to compute the monthly
 * distinct-count of pet owners who performed a qualifying action. One row per distinct
 * owner within a calendar month and measure; the unique constraint keeps repeated
 * actions of the same owner within the same month idempotent.
 */
@Entity
@Table(name = "metering_owner_month",
		uniqueConstraints = @UniqueConstraint(name = "uq_metering_owner_month",
				columnNames = { "measure_key", "year_month", "owner_id" }))
public class MeteringOwnerMonth {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@Column(name = "measure_key", nullable = false, length = 80)
	private String measureKey;

	@Column(name = "year_month", nullable = false, length = 7)
	private String yearMonth;

	@Column(name = "owner_id", nullable = false)
	private Integer ownerId;

	@Column(name = "recorded_at", nullable = false)
	private Instant recordedAt;

	public MeteringOwnerMonth() {
	}

	public MeteringOwnerMonth(String measureKey, String yearMonth, Integer ownerId, Instant recordedAt) {
		this.measureKey = measureKey;
		this.yearMonth = yearMonth;
		this.ownerId = ownerId;
		this.recordedAt = recordedAt;
	}

	public Long getId() {
		return this.id;
	}

	public void setId(Long id) {
		this.id = id;
	}

	public String getMeasureKey() {
		return this.measureKey;
	}

	public void setMeasureKey(String measureKey) {
		this.measureKey = measureKey;
	}

	public String getYearMonth() {
		return this.yearMonth;
	}

	public void setYearMonth(String yearMonth) {
		this.yearMonth = yearMonth;
	}

	public Integer getOwnerId() {
		return this.ownerId;
	}

	public void setOwnerId(Integer ownerId) {
		this.ownerId = ownerId;
	}

	public Instant getRecordedAt() {
		return this.recordedAt;
	}

	public void setRecordedAt(Instant recordedAt) {
		this.recordedAt = recordedAt;
	}

}
