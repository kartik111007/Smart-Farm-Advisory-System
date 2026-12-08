/*
  SMART FARM ADVISORY SYSTEM
  ESP32 DevKit V1 + DHT11 + capacitive soil moisture + rain module
  + LDR module + waterproof DS18B20

  Wiring:
  DHT11:       VCC=3V3, GND=GND, DATA=GPIO4
  Soil:        VCC=3V3, GND=GND, AO=GPIO34
  Rain module: VCC=3V3, GND=GND, AO=GPIO35
  LDR module:  VCC=3V3, GND=GND, AO=GPIO32
  DS18B20:     red=3V3, black=GND, yellow(DATA)=GPIO16

  DS18B20 needs a 4.7k pull-up from DATA to 3V3 unless your module
  already has one onboard. Check your module's pin labels/wiring.
*/

#include <WiFi.h>
#include <WebServer.h>
#include <DHT.h>
#include <OneWire.h>
#include <DallasTemperature.h>

const char* WIFI_SSID = "YOUR_WIFI_NAME";
const char* WIFI_PASSWORD = "YOUR_WIFI_PASSWORD";

#define DHT_PIN 4
#define DHT_TYPE DHT11
#define SOIL_PIN 34
#define RAIN_PIN 35
#define LDR_PIN 32
#define DS18B20_PIN 16

// Calibrate these values using your own sensor readings.
const int SOIL_DRY = 3200;
const int SOIL_WET = 1400;
const int LIGHT_DARK = 500;
const int LIGHT_BRIGHT = 3500;
const int RAIN_WET_THRESHOLD = 2500; // Assumes lower ADC = wet. Verify!

DHT dht(DHT_PIN, DHT_TYPE);
OneWire oneWire(DS18B20_PIN);
DallasTemperature ds18b20(&oneWire);
WebServer server(80);

float airTemperature = NAN;
float humidity = NAN;
float soilTemperature = NAN;
int soilRaw = 0;
int rainRaw = 0;
int lightRaw = 0;
int soilPercent = 0;
int lightPercent = 0;
bool rainDetected = false;

int toPercent(int raw, int dryOrDark, int wetOrBright) {
  if (dryOrDark == wetOrBright) return 0;
  int value = (int)((float)(raw - dryOrDark) * 100.0 /
                    (float)(wetOrBright - dryOrDark));
  return constrain(value, 0, 100);
}

void readSensors() {
  float t = dht.readTemperature();
  float h = dht.readHumidity();

  if (!isnan(t)) airTemperature = t;
  if (!isnan(h)) humidity = h;

  ds18b20.requestTemperatures();
  float st = ds18b20.getTempCByIndex(0);
  if (st != DEVICE_DISCONNECTED_C && st > -55 && st < 125) {
    soilTemperature = st;
  }

  soilRaw = analogRead(SOIL_PIN);
  rainRaw = analogRead(RAIN_PIN);
  lightRaw = analogRead(LDR_PIN);

  // For this calibration, dry soil gives higher ADC and wet soil lower ADC.
  soilPercent = toPercent(soilRaw, SOIL_DRY, SOIL_WET);
  lightPercent = toPercent(lightRaw, LIGHT_DARK, LIGHT_BRIGHT);
  rainDetected = (rainRaw < RAIN_WET_THRESHOLD);
}

void handleRoot() {
  server.send(200, "text/plain",
              "Smart Farm Advisory ESP32 is running. Open /data for sensor JSON.");
}

void handleData() {
  String json = "{";
  json += "\"airTemperature\":" + String(isnan(airTemperature) ? -999.0 : airTemperature, 1) + ",";
  json += "\"humidity\":" + String(isnan(humidity) ? -999.0 : humidity, 1) + ",";
  json += "\"soilTemperature\":" + String(isnan(soilTemperature) ? -999.0 : soilTemperature, 1) + ",";
  json += "\"soilMoisture\":" + String(soilPercent) + ",";
  json += "\"soilRaw\":" + String(soilRaw) + ",";
  json += "\"rainDetected\":" + String(rainDetected ? "true" : "false") + ",";
  json += "\"rainRaw\":" + String(rainRaw) + ",";
  json += "\"lightIntensity\":" + String(lightPercent) + ",";
  json += "\"lightRaw\":" + String(lightRaw);
  json += "}";
  server.send(200, "application/json", json);
}

void setup() {
  Serial.begin(115200);
  analogReadResolution(12); // 0 to 4095
  dht.begin();
  ds18b20.begin();

  WiFi.mode(WIFI_STA);
  WiFi.begin(WIFI_SSID, WIFI_PASSWORD);
  Serial.print("Connecting to Wi-Fi");

  while (WiFi.status() != WL_CONNECTED) {
    delay(500);
    Serial.print(".");
  }

  Serial.println();
  Serial.println("Wi-Fi connected.");
  Serial.print("ESP32 IP address: ");
  Serial.println(WiFi.localIP());
  Serial.println("Open http://ESP32_IP/data");

  readSensors();
  server.on("/", HTTP_GET, handleRoot);
  server.on("/data", HTTP_GET, handleData);
  server.begin();
  Serial.println("HTTP server started.");
}

unsigned long lastRead = 0;

void loop() {
  server.handleClient();

  if (millis() - lastRead >= 2500) {
    lastRead = millis();
    readSensors();

    Serial.printf("Air: %.1f C | Humidity: %.1f %% | Soil: %d %% | Soil temp: %.1f C | Rain: %s | Light: %d %%\n",
      airTemperature, humidity, soilPercent, soilTemperature,
      rainDetected ? "YES" : "NO", lightPercent);
  }
}
