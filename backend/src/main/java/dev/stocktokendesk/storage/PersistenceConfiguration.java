package dev.stocktokendesk.storage;

import dev.stocktokendesk.market.index.PoolActivityAggregateRepository;
import dev.stocktokendesk.market.index.PoolActivityRepository;
import dev.stocktokendesk.market.index.PoolSyncJobRepository;
import dev.stocktokendesk.market.range.RangeAnalysisMapper;
import dev.stocktokendesk.market.range.TimeRangeMapper;
import dev.stocktokendesk.swapindex.SwapIndexMapper;
import javax.sql.DataSource;
import org.apache.ibatis.session.SqlSessionFactory;
import org.mybatis.spring.SqlSessionTemplate;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration(proxyBeanMethods = false)
class PersistenceConfiguration {
    @Bean
    DataSource dataSource() {
        return ProjectDatabase.fromEnvironment();
    }

    @Bean
    SqlSessionFactory mapperFactory(DataSource db) {
        return MapperSessions.factory(db);
    }

    @Bean
    PoolSyncJobRepository poolSyncJobRepository(SqlSessionFactory factory) {
        return new SqlSessionTemplate(factory).getMapper(PoolSyncJobRepository.class);
    }

    @Bean
    PoolActivityRepository poolActivityRepository(SqlSessionFactory factory) {
        return new SqlSessionTemplate(factory).getMapper(PoolActivityRepository.class);
    }

    @Bean
    PoolActivityAggregateRepository poolActivityAggregateRepository(SqlSessionFactory factory) {
        return new SqlSessionTemplate(factory).getMapper(PoolActivityAggregateRepository.class);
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
}
