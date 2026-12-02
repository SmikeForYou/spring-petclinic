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

import java.io.Serializable;
import java.util.Objects;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import jakarta.persistence.EmbeddedId;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;

/**
 * Durable record of a distinct {@link org.springframework.samples.petclinic.owner.Owner}
 * observed in a given calendar month. The composite primary key
 * ({@code year_month}, {@code owner_id}) makes distinct recording idempotent: a repeated
 * insert for an owner already seen in a month raises a constraint violation that the
 * collector swallows.
 */
@Entity
@Table(name = "monthly_active_owner")
public class MonthlyActiveOwner implements Serializable {

	@EmbeddedId
	private MonthlyActiveOwnerId id;

	public MonthlyActiveOwner() {
	}

	public MonthlyActiveOwner(String yearMonth, Integer ownerId) {
		this.id = new MonthlyActiveOwnerId(yearMonth, ownerId);
	}

	public MonthlyActiveOwnerId getId() {
		return this.id;
	}

	public void setId(MonthlyActiveOwnerId id) {
		this.id = id;
	}

	@Embeddable
	public static class MonthlyActiveOwnerId implements Serializable {

		@Column(name = "year_month", nullable = false, length = 7)
		private String yearMonth;

		@Column(name = "owner_id", nullable = false)
		private Integer ownerId;

		public MonthlyActiveOwnerId() {
		}

		public MonthlyActiveOwnerId(String yearMonth, Integer ownerId) {
			this.yearMonth = yearMonth;
			this.ownerId = ownerId;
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

		@Override
		public boolean equals(Object other) {
			if (this == other) {
				return true;
			}
			if (!(other instanceof MonthlyActiveOwnerId that)) {
				return false;
			}
			return Objects.equals(this.yearMonth, that.yearMonth) && Objects.equals(this.ownerId, that.ownerId);
		}

		@Override
		public int hashCode() {
			return Objects.hash(this.yearMonth, this.ownerId);
		}

	}

}
