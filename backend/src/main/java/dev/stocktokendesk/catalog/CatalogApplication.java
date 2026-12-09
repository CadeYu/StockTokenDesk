package dev.stocktokendesk.catalog;

import dev.stocktokendesk.market.range.RangeAnalysisMapper;
import dev.stocktokendesk.market.range.TimeRangeMapper;
import dev.stocktokendesk.storage.ProjectDatabase;
import dev.stocktokendesk.storage.MapperSessions;
import javax.sql.DataSource;
import org.apache.ibatis.session.SqlSessionFactory;
import dev.stocktokendesk.swapindex.SwapIndexMapper;
import org.mybatis.spring.SqlSessionTemplate;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.autoconfigure.flyway.FlywayAutoConfiguration;
import org.springframework.context.annotation.Bean;

@SpringBootApplication(scanBasePackages = "dev.stocktokendesk", exclude = FlywayAutoConfiguration.class)
public class CatalogApplication {
    public static void main(String[] args) {
        SpringApplication.run(CatalogApplication.class, args);
    }

    @Bean
    DataSource dataSource() {
        return ProjectDatabase.fromEnvironment();
    }

    @Bean
    SqlSessionFactory mapperFactory(DataSource db) {
        return MapperSessions.factory(db);
    }

    @Bean
    SwapIndexMapper swapIndexMapper(SqlSessionFactory factory) {
        return new SqlSessionTemplate(factory).getMapper(SwapIndexMapper.class);
    }

    @Bean
    RangeAnalysisMapper rangeAnalysisMapper(SqlSessionFactory factory) {
        return new SqlSessionTemplate(factory).getMapper(RangeAnalysisMapper.class);
    }

    @Bean
    TimeRangeMapper timeRangeMapper(SqlSessionFactory factory) {
        return new SqlSessionTemplate(factory).getMapper(TimeRangeMapper.class);
    }

    @Bean
    CatalogDao catalogDao(SqlSessionFactory factory) {
        return new CatalogDao(factory);
    }

    @Bean
    CatalogService catalogService(CatalogDao dao) {
        return new CatalogService(dao);
    }
}
