package dev.stocktokendesk.catalog;

import java.time.Clock;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.annotation.Scheduled;

@Configuration(proxyBeanMethods = false)
@EnableScheduling
@ConditionalOnProperty(name = "SEC_COMPANY_REFRESH_ENABLED", havingValue = "true")
class SecCompanyRefresh {
    private static final String REFRESH_CRON_PROPERTY = "SEC_COMPANY_REFRESH_CRON";
    private static final String DEFAULT_REFRESH_CRON = "0 0 3 * * *";
    private final SecCompanyMapper mapper;
    private final SecSubmissionClient client;

    SecCompanyRefresh(SecCompanyMapper mapper, @Value("${SEC_USER_AGENT}") String agent) {
        this.mapper = mapper;
        this.client = new SecSubmissionClient(agent);
    }

    @Scheduled(cron = "${" + REFRESH_CRON_PROPERTY + ":" + DEFAULT_REFRESH_CRON + "}", zone = "UTC")
    void refresh() throws Exception {
        SecCompanySync.sync(mapper, client, Clock.systemUTC());
    }
}
