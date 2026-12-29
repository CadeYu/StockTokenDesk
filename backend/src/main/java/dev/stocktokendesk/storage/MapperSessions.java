package dev.stocktokendesk.storage;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.spring.MybatisSqlSessionFactoryBean;
import javax.sql.DataSource;
import org.apache.ibatis.session.LocalCacheScope;
import org.apache.ibatis.session.SqlSessionFactory;
import org.springframework.core.io.support.PathMatchingResourcePatternResolver;

public final class MapperSessions {
    private MapperSessions() {}

    public static SqlSessionFactory factory(DataSource db) {
        MybatisConfiguration config = new MybatisConfiguration();
        config.setLocalCacheScope(LocalCacheScope.STATEMENT);
        MybatisSqlSessionFactoryBean factory = new MybatisSqlSessionFactoryBean();
        factory.setDataSource(db);
        factory.setConfiguration(config);
        try {
            factory.setMapperLocations(new PathMatchingResourcePatternResolver().getResources("classpath*:mapper/*.xml"));
            return factory.getObject();
        } catch (Exception failure) {
            throw new IllegalStateException(StorageMessages.MAPPER_INITIALIZATION_FAILED, failure);
        }
    }
}
