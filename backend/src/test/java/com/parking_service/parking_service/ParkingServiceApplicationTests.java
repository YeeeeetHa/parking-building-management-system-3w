package com.parking_service.parking_service;

import static org.assertj.core.api.Assertions.assertThat;

import com.parking_service.parking_service.common.config.AppProperties;
import org.junit.jupiter.api.Test;

class ParkingServiceApplicationTests {

	@Test
	void defaultAppPropertiesMatchExpectedDefaults() {
		AppProperties props = new AppProperties();
		assertThat(props.getAuth().getSessionTtl().toHours()).isEqualTo(8);
		assertThat(props.getAuth().getOtpTtl().toMinutes()).isEqualTo(5);
		assertThat(props.getAuth().getResetTokenTtl().toMinutes()).isEqualTo(10);
		assertThat(props.getCors().getAllowedOrigins()).contains("http://localhost:5173");
	}

}
