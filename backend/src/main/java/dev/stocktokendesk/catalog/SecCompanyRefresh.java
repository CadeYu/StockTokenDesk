package dev.stocktokendesk.catalog;

import java.time.Clock;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.annotation.Scheduled;

@Configuration(proxyBeanMethods = false)
@EnableScheduling
@ConditionalOnProperty(name = CatalogPropertyKeys.SEC_REFRESH_ENABLED, havingValue = SecCompanyRefresh.ENABLED)
class SecCompanyRefresh {
    static final String ENABLED = "true";
    private static final String REFRESH_ZONE = "UTC";
    private static final String DEFAULT_REFRESH_CRON = "0 0 3 * * *";
    private final SecCompanyMapper mapper;
    private final SecSubmissionClient client;

    SecCompanyRefresh(SecCompanyMapper mapper, @Value("${" + CatalogPropertyKeys.SEC_USER_AGENT + "}") String agent) {
        this.mapper = mapper;
        this.client = new SecSubmissionClient(agent);
    }

    @Scheduled(cron = "${" + CatalogPropertyKeys.SEC_REFRESH_CRON + ":" + DEFAULT_REFRESH_CRON + "}", zone = REFRESH_ZONE)
    void refresh() throws Exception {
        SecCompanySync.sync(mapper, client, Clock.systemUTC());
    }
}
