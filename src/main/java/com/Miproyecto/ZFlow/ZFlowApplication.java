package com.Miproyecto.ZFlow;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cache.CacheManager;
import org.springframework.cache.annotation.EnableCaching;
import org.springframework.cache.concurrent.ConcurrentMapCacheManager;
import org.springframework.context.annotation.Bean;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@EnableCaching
@EnableScheduling
public class ZFlowApplication {

	public static void main(String[] args) {
		loadEnv();
		SpringApplication.run(ZFlowApplication.class, args);
	}

	@Bean
	public CacheManager cacheManager() {
		return new ConcurrentMapCacheManager("prioridades");
	}

	private static void loadEnv() {
		java.io.File envFile = findEnvFile(new java.io.File("."));
		if (envFile != null && envFile.exists()) {
			System.out.println("Loading environment variables from: " + envFile.getAbsolutePath());
			try (java.io.BufferedReader reader = new java.io.BufferedReader(new java.io.FileReader(envFile))) {
				String line;
				while ((line = reader.readLine()) != null) {
					line = line.trim();
					if (line.isEmpty() || line.startsWith("#")) {
						continue;
					}
					int eqIdx = line.indexOf('=');
					if (eqIdx > 0) {
						String key = line.substring(0, eqIdx).trim();
						String value = line.substring(eqIdx + 1).trim();
						// Remove surrounding quotes if present
						if (value.startsWith("\"") && value.endsWith("\"") && value.length() > 1) {
							value = value.substring(1, value.length() - 1);
						} else if (value.startsWith("'") && value.endsWith("'") && value.length() > 1) {
							value = value.substring(1, value.length() - 1);
						}
						System.setProperty(key, value);
					}
				}
			} catch (java.io.IOException e) {
				System.err.println("Failed to load .env file: " + e.getMessage());
			}
		} else {
			System.out.println("No .env file found, relying on system environment.");
		}
	}

	private static java.io.File findEnvFile(java.io.File dir) {
		if (dir == null) return null;
		
		String[] paths = {
			".env",
			"Proyecto/.env",
			"Proyecto/ZFlow/.env",
			"Proyecto/zflow-backend/.env",
			"zflow-backend/.env"
		};
		
		for (String path : paths) {
			java.io.File file = new java.io.File(dir, path);
			if (file.exists()) {
				return file;
			}
		}
		
		java.io.File parent = dir.getAbsoluteFile().getParentFile();
		if (parent != null) {
			for (String path : paths) {
				java.io.File file = new java.io.File(parent, path);
				if (file.exists()) {
					return file;
				}
			}
			java.io.File grandParent = parent.getParentFile();
			if (grandParent != null) {
				for (String path : paths) {
					java.io.File file = new java.io.File(grandParent, path);
					if (file.exists()) {
						return file;
					}
				}
			}
		}
		return null;
	}

}

