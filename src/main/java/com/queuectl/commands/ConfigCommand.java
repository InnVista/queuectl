package com.queuectl.commands;

import com.queuectl.db.ConfigEntity;
import com.queuectl.db.ConfigRepository;
import com.queuectl.db.JpaUtil;
import jakarta.persistence.EntityManager;
import picocli.CommandLine.Command;
import picocli.CommandLine.Parameters;

import java.util.List;

@Command(name = "config", description = "Manage queuectl configuration",
         subcommands = { ConfigCommand.Show.class, ConfigCommand.Set.class, ConfigCommand.Reset.class })
public class ConfigCommand {

    @Command(name = "show", description = "Show all configuration values")
    static class Show implements Runnable {
        @Override
        public void run() {
            EntityManager em = JpaUtil.getEntityManager();
            ConfigRepository repo = new ConfigRepository(em);
            List<ConfigEntity> configs = repo.getAll();
            if (configs.isEmpty()) {
                System.out.println("⚙️  No configuration set. Using defaults.");
            } else {
                System.out.println("⚙️  Current configuration:");
                for (ConfigEntity c : configs) {
                    System.out.printf("  %s = %s%n", c.getKey(), c.getValue());
                }
            }
            em.close();
        }
    }

    @Command(name = "set", description = "Set a configuration value (e.g., max-retries 5 or backoff-base 3)")
    static class Set implements Runnable {
        @Parameters(index = "0", description = "Config key (max-retries or backoff-base)")
        private String key;

        @Parameters(index = "1", description = "Value for the configuration")
        private String value;

        @Override
        public void run() {
            EntityManager em = JpaUtil.getEntityManager();
            ConfigRepository repo = new ConfigRepository(em);

            switch (key) {
                case "max-retries":
                    repo.save("maxRetries", value);
                    break;
                case "backoff-base":
                    repo.save("backoffBase", value);
                    break;
                default:
                    System.out.println("⚠️  Unknown key. Supported keys: max-retries, backoff-base");
                    em.close();
                    return;
            }

            System.out.printf("✅ Updated configuration: %s = %s%n", key, value);
            em.close();
        }
    }

    @Command(name = "reset", description = "Reset configuration to defaults")
    static class Reset implements Runnable {
        @Override
        public void run() {
            EntityManager em = JpaUtil.getEntityManager();
            ConfigRepository repo = new ConfigRepository(em);
            repo.save("maxRetries", "3");
            repo.save("backoffBase", "2");
            System.out.println("♻️  Configuration reset to defaults (maxRetries=3, backoffBase=2)");
            em.close();
        }
    }
}
