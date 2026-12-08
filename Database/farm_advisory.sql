CREATE DATABASE IF NOT EXISTS farm_advisory;

USE farm_advisory;

CREATE TABLE IF NOT EXISTS sensor_readings (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    air_temperature DECIMAL(5,2),
    humidity DECIMAL(5,2),
    soil_temperature DECIMAL(5,2),
    soil_moisture INT,
    rain_detected BOOLEAN,
    light_intensity INT,
    soil_raw INT,
    rain_raw INT,
    light_raw INT,
    recorded_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

-- Display all stored sensor readings
SELECT * FROM sensor_readings ORDER BY id DESC;
