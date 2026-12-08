# Smart-Farm-Advisory-System
IoT-based Smart Farm Advisory System using ESP32, JavaFX, MySQL and real-time sensor monitoring.
# Smart Farm Advisory System

An IoT-based smart agriculture monitoring and advisory system that collects real-time environmental and soil data using an ESP32 and multiple sensors. The system displays sensor readings through a JavaFX dashboard, stores historical data in a MySQL database, and provides basic farming recommendations based on monitored conditions.

## Overview

The Smart Farm Advisory System is designed to help monitor important agricultural parameters such as air temperature, humidity, soil temperature, soil moisture, rainfall and light intensity.

An ESP32 collects data from connected sensors and transmits it over Wi-Fi. A JavaFX desktop application retrieves the readings, displays them through a dashboard and stores the data in a MySQL database using JDBC.

The system also provides basic advisory suggestions based on predefined threshold values.

## Key Features

- Real-time environmental and soil condition monitoring
- ESP32-based wireless sensor data collection
- JavaFX desktop dashboard
- Automatic MySQL data storage using JDBC
- Historical sensor readings
- Basic farming advisory recommendations
- Automatic data retrieval at regular intervals
- Visual representation of sensor readings

## System Architecture

The system consists of four main layers:

1. **Sensing Layer:** Sensors collect environmental and soil parameters.
2. **Communication Layer:** ESP32 processes sensor readings and transmits data over Wi-Fi using HTTP.
3. **Processing and Storage Layer:** Java application receives readings and stores them in MySQL using JDBC.
4. **Application Layer:** JavaFX dashboard displays real-time readings, historical data and advisory information.

## Hardware Requirements

| Component | Purpose |
|---|---|
| ESP32 DevKit V1 | Main microcontroller and Wi-Fi communication |
| DHT11 | Air temperature and humidity |
| Capacitive Soil Moisture Sensor | Soil moisture monitoring |
| Rain Sensor Module | Rain detection |
| LDR Sensor Module | Light intensity monitoring |
| DS18B20 | Soil temperature monitoring |
| Breadboard | Circuit connections |
| Jumper Wires | Hardware connections |

## Software Requirements

- Arduino IDE
- ESP32 Board Package
- Java Development Kit (JDK 17 or later)
- JavaFX SDK
- Eclipse IDE
- MySQL Server
- MySQL Workbench
- MySQL Connector/J

## Project Structure

```text
Smart-Farm-Advisory-System/
│
├── ESP32/
│   └── SmartFarmESP32.ino
│
├── Database/
│   └── farm_advisory.sql
│
├── Java/
│   └── FarmAdvisoryApp.java
│
└── README.md
```

## Installation and Setup

### 1. ESP32 Configuration

1. Install Arduino IDE.
2. Install the following libraries:
   - DHT sensor library by Adafruit
   - Adafruit Unified Sensor
   - OneWire
   - DallasTemperature
3. Open `ESP32/SmartFarmESP32.ino`.
4. Configure your Wi-Fi credentials:

```cpp
#define WIFI_SSID "YOUR_WIFI_NAME"
#define WIFI_PASSWORD "YOUR_WIFI_PASSWORD"
```

5. Select the appropriate ESP32 board and COM port.
6. Upload the sketch to the ESP32.
7. Open Serial Monitor at **115200 baud** and note the IP address.
8. Test the endpoint in a browser:

```text
http://YOUR_ESP32_IP/data
```

Confirm that the sensor readings are returned in JSON format.

### 2. MySQL Database Setup

1. Install and start MySQL Server.
2. Open MySQL Workbench.
3. Open `Database/farm_advisory.sql`.
4. Execute the SQL script to create the database and table.
5. Verify that the `sensor_readings` table has been created.

Database name: `farm_advisory`

Table name: `sensor_readings`

Keep these names unchanged unless you also update the Java application.

### 3. Java Application Setup

1. Install JDK 17 or later.
2. Open Eclipse IDE.
3. Create a normal Java project. Do not create `module-info.java`.
4. Place `FarmAdvisoryApp.java` inside the `src` folder.
5. Add the JavaFX SDK libraries and MySQL Connector/J JAR to the project's Build Path.
6. Configure the JavaFX VM arguments.

Example VM arguments:

```text
--module-path "PATH_TO_JAVAFX_SDK/lib" --add-modules javafx.controls,javafx.fxml --enable-native-access=javafx.graphics
```

7. Open `FarmAdvisoryApp.java`.
8. Update the ESP32 URL:

```java
ESP32_URL = "http://YOUR_ESP32_IP/data";
```

9. Configure your MySQL username and password:

```java
DB_USER = "YOUR_MYSQL_USERNAME";
DB_PASSWORD = "YOUR_MYSQL_PASSWORD";
```

Use your actual local configuration values. Do not commit real passwords or Wi-Fi credentials to GitHub.

**Note:** The JavaFX SDK library folder must be available at runtime through the module path. The MySQL Connector/J JAR must also be available on the application's classpath.

## Running the Application

Follow this order to run the complete system:

1. Start MySQL Server.
2. Power on the ESP32.
3. Connect the ESP32 and computer to the same Wi-Fi network.
4. Verify the ESP32 `/data` endpoint in a browser.
5. Run `FarmAdvisoryApp.java` from Eclipse.
6. Monitor real-time readings and historical records in the dashboard.

The Java application polls the ESP32 every **5 seconds** and stores a database record for each successful poll.

## Database Design

The system uses a MySQL database named `farm_advisory`.

The `sensor_readings` table stores:

| Column | Description |
|---|---|
| id | Unique record identifier |
| air_temperature | Air temperature |
| humidity | Relative humidity |
| soil_temperature | Soil temperature |
| soil_moisture | Soil moisture percentage |
| rain_detected | Rain detection status |
| light_intensity | Light intensity percentage |
| soil_raw | Raw soil sensor reading |
| rain_raw | Raw rain sensor reading |
| light_raw | Raw light sensor reading |
| recorded_at | Date and time of record insertion |

## Dashboard Preview

Add actual screenshots of the running application below.

<!-- Add JavaFX dashboard screenshot here -->

<!-- Add sensor readings and advisory screenshot here -->

<!-- Add MySQL database screenshot here -->

## Hardware Setup

Add a photograph of the completed ESP32 and sensor connections.

<!-- Add actual hardware setup photograph here -->

## Calibration and Limitations

- Soil moisture and light percentages depend on calibration values defined in the ESP32 firmware.
- Calibrate `SOIL_DRY`, `SOIL_WET`, `LIGHT_DARK` and `LIGHT_BRIGHT` according to the actual sensors.
- Rain detection thresholds depend on the rain sensor module. Verify dry and wet readings before adjusting the threshold.
- The DHT11 is a basic environmental sensor and has limited accuracy.
- The DS18B20 probe should be installed carefully, with cable connections protected from moisture.
- Advisory thresholds are demonstration values and are not crop-specific agricultural recommendations.
- Sensor analog outputs connected to ESP32 ADC pins must never exceed 3.3V.
- A bare DS18B20 probe requires a 4.7kΩ pull-up resistor between DATA and 3.3V unless the module already includes one.

## Technologies Used

| Technology | Application |
|---|---|
| ESP32 | Sensor data acquisition |
| Arduino C++ | Microcontroller programming |
| Wi-Fi and HTTP | Data communication |
| Java | Application logic |
| JavaFX | Desktop user interface |
| JDBC | Database connectivity |
| MySQL | Data storage |
| Eclipse IDE | Java development |

## Future Improvements

- Crop-specific advisory recommendations
- Cloud-based monitoring and remote access
- Mobile application integration
- Historical data analytics and trend prediction
- Weather API integration
- Machine learning-based agricultural recommendations

## License

This project is developed for educational and demonstration purposes.
