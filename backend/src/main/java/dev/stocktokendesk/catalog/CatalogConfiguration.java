package dev.stocktokendesk.catalog;

import org.apache.ibatis.session.SqlSessionFactory;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration(proxyBeanMethods = false)
class CatalogConfiguration {
    @Bean
    CatalogDao catalogDao(SqlSessionFactory factory) {
        return new CatalogDao(factory);
    }

    @Bean
    CatalogService catalogService(CatalogDao dao) {
        return new CatalogService(dao);
    }
}
