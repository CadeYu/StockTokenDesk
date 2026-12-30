package dev.stocktokendesk.catalog;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.net.URI;
import org.springframework.http.HttpHeaders;
import org.springframework.core.env.Environment;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.reactive.function.client.WebClient;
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
    AssetCoverageMapper assetCoverageMapper(SqlSessionFactory factory) {
        return new org.mybatis.spring.SqlSessionTemplate(factory).getMapper(AssetCoverageMapper.class);
    }

    @Bean
    AssetCoverageService assetCoverageService(AssetCoverageMapper mapper) {
        return new AssetCoverageService(mapper);
    }

    @Bean
    AssetPresentationMapper assetPresentationMapper(SqlSessionFactory factory) {
        return new org.mybatis.spring.SqlSessionTemplate(factory).getMapper(AssetPresentationMapper.class);
    }

    @Bean
    AssetPresentationService assetPresentationService(CatalogService catalogService, AssetPresentationMapper mapper) {
        return new AssetPresentationService(catalogService, mapper);
    }

    @Bean
    AssetPresentationReviewMapper assetPresentationReviewMapper(SqlSessionFactory factory) {
        return new org.mybatis.spring.SqlSessionTemplate(factory).getMapper(AssetPresentationReviewMapper.class);
    }

    @Bean
    AssetPresentationReviewService assetPresentationReviewService(AssetPresentationReviewMapper mapper,
                                                                  javax.sql.DataSource dataSource,
                                                                  Environment environment) {
        return new AssetPresentationReviewService(mapper,
                new TransactionTemplate(new DataSourceTransactionManager(dataSource)),
                java.time.Clock.systemUTC(),
                environment.getProperty(CatalogPropertyKeys.ADMIN_TOKEN, ""));
    }

    @Bean
    CompanyProfileCandidateMapper companyProfileCandidateMapper(SqlSessionFactory factory) {
        return new org.mybatis.spring.SqlSessionTemplate(factory).getMapper(CompanyProfileCandidateMapper.class);
    }

    @Bean
    SecCompanyTickerReferenceClient secCompanyTickerReferenceClient(Environment environment,
                                                                      WebClient.Builder builder,
                                                                      ObjectMapper objectMapper) {
        String configuredUrl = environment.getProperty(CatalogPropertyKeys.SEC_COMPANY_TICKERS_URL,
                SecHttpDefaults.COMPANY_TICKERS_URL);
        return SecCompanyTickerReferenceApiClient.create(
                builder.defaultHeader(HttpHeaders.USER_AGENT,
                        environment.getProperty(CatalogPropertyKeys.SEC_USER_AGENT, SecHttpDefaults.USER_AGENT)),
                objectMapper, URI.create(configuredUrl));
    }

    @Bean
    CompanyProfileCandidateSyncService companyProfileCandidateSyncService(CatalogService catalogService,
                                                                           CompanyProfileCandidateMapper mapper,
                                                                           SecCompanyTickerReferenceClient referenceClient) {
        return new CompanyProfileCandidateSyncService(catalogService, mapper, referenceClient,
                java.time.Clock.systemUTC());
    }

    @Bean
    SecurityFundIdentityMapper securityFundIdentityMapper(SqlSessionFactory factory) {
        return new org.mybatis.spring.SqlSessionTemplate(factory).getMapper(SecurityFundIdentityMapper.class);
    }

    @Bean
    SecMutualFundReferenceClient secMutualFundReferenceClient(Environment environment,
                                                               WebClient.Builder builder,
                                                               ObjectMapper objectMapper) {
        String configuredUrl = environment.getProperty(CatalogPropertyKeys.SEC_MUTUAL_FUNDS_URL,
                SecHttpDefaults.MUTUAL_FUNDS_URL);
        return SecMutualFundReferenceApiClient.create(
                builder.defaultHeader(HttpHeaders.USER_AGENT,
                        environment.getProperty(CatalogPropertyKeys.SEC_USER_AGENT, SecHttpDefaults.USER_AGENT)),
                objectMapper, URI.create(configuredUrl));
    }

    @Bean
    SecurityFundIdentitySyncService securityFundIdentitySyncService(CatalogService catalogService,
                                                                    CompanyProfileCandidateMapper candidateMapper,
                                                                    SecurityFundIdentityMapper mapper,
                                                                    SecMutualFundReferenceClient referenceClient,
                                                                    javax.sql.DataSource dataSource) {
        return new SecurityFundIdentitySyncService(catalogService, candidateMapper, mapper, referenceClient,
                new TransactionTemplate(new DataSourceTransactionManager(dataSource)), java.time.Clock.systemUTC());
    }

    @Bean
    SecurityMasterReviewMapper securityMasterReviewMapper(SqlSessionFactory factory) {
        return new org.mybatis.spring.SqlSessionTemplate(factory).getMapper(SecurityMasterReviewMapper.class);
    }

    @Bean
    SecurityMasterReviewService securityMasterReviewService(SecurityMasterReviewMapper reviewMapper,
                                                            SecurityMasterMapper securityMasterMapper,
                                                            CompanyProfileMapper companyProfileMapper,
                                                            SecurityFundIdentityMapper fundIdentityMapper,
                                                            javax.sql.DataSource dataSource,
                                                            ObjectMapper objectMapper,
                                                            Environment environment) {
        return new SecurityMasterReviewService(reviewMapper, securityMasterMapper, companyProfileMapper,
                fundIdentityMapper,
                new TransactionTemplate(new DataSourceTransactionManager(dataSource)), java.time.Clock.systemUTC(),
                objectMapper, environment.getProperty(CatalogPropertyKeys.ADMIN_TOKEN, ""));
    }

    @Bean
    CompanyProfileMapper companyProfileMapper(SqlSessionFactory factory) {
        return new org.mybatis.spring.SqlSessionTemplate(factory).getMapper(CompanyProfileMapper.class);
    }

    @Bean
    CompanyProfileService companyProfileService(CatalogService catalogService, CompanyProfileMapper mapper) {
        return new CompanyProfileService(catalogService, mapper);
    }

    @Bean
    FinancialCoverageMapper financialCoverageMapper(SqlSessionFactory factory) {
        return new org.mybatis.spring.SqlSessionTemplate(factory).getMapper(FinancialCoverageMapper.class);
    }

    @Bean
    FinancialCoverageService financialCoverageService(FinancialCoverageMapper mapper, Environment environment) {
        return new FinancialCoverageService(mapper, environment.getProperty(CatalogPropertyKeys.ADMIN_TOKEN, ""));
    }

    @Bean
    FinancialMetricMapper financialMetricMapper(SqlSessionFactory factory) {
        return new org.mybatis.spring.SqlSessionTemplate(factory).getMapper(FinancialMetricMapper.class);
    }

    @Bean
    FinancialMetricService financialMetricService(CatalogService catalogService, FinancialMetricMapper mapper) {
        return new FinancialMetricService(catalogService, mapper);
    }

    @Bean
    SecurityMasterMapper securityMasterMapper(SqlSessionFactory factory) {
        return new org.mybatis.spring.SqlSessionTemplate(factory).getMapper(SecurityMasterMapper.class);
    }

    @Bean
    SecurityMasterService securityMasterService(SecurityMasterMapper mapper) {
        return new SecurityMasterService(mapper);
    }

    @Bean
    FinancialMetricPersistenceService financialMetricPersistenceService(FinancialMetricMapper mapper) {
        return new FinancialMetricPersistenceService(mapper);
    }

    @Bean
    SecCompanyFactsNormalizer secCompanyFactsNormalizer() {
        return new SecCompanyFactsNormalizer();
    }

    @Bean
    SecCompanyFactsClient secCompanyFactsClient(Environment environment, WebClient.Builder builder, ObjectMapper objectMapper) {
        String configuredBaseUrl = environment.getProperty(CatalogPropertyKeys.SEC_COMPANY_FACTS_BASE_URL,
                SecHttpDefaults.COMPANY_FACTS_BASE_URL);
        URI baseUrl = URI.create(configuredBaseUrl);
        return SecCompanyFactsClient.create(builder.defaultHeader(HttpHeaders.USER_AGENT,
                environment.getProperty(CatalogPropertyKeys.SEC_USER_AGENT, SecHttpDefaults.USER_AGENT)),
                objectMapper, baseUrl);
    }

    @Bean
    FinancialMetricSyncService financialMetricSyncService(SecurityMasterService securityMasterService,
                                                          SecCompanyFactsClient client,
                                                          SecCompanyFactsNormalizer normalizer,
                                                          FinancialMetricPersistenceService persistence,
                                                          SecurityFundIdentityMapper fundIdentityMapper) {
        return new FinancialMetricSyncService(securityMasterService, client, normalizer, persistence,
                fundIdentityMapper);
    }

    @Bean
    FinancialPresentationPolicyMapper financialPresentationPolicyMapper(SqlSessionFactory factory) {
        return new org.mybatis.spring.SqlSessionTemplate(factory).getMapper(FinancialPresentationPolicyMapper.class);
    }

    @Bean
    SecCompanyMapper secCompanyMapper(SqlSessionFactory factory) {
        return new org.mybatis.spring.SqlSessionTemplate(factory).getMapper(SecCompanyMapper.class);
    }

    @Bean
    AssetHomepageService assetHomepageService(CatalogService catalogService,
                                              SecCompanyMapper snapshots,
                                              AssetPresentationService presentationService,
                                              CompanyProfileService companyProfileService,
                                              FinancialMetricService financialMetricService,
                                              SecurityMasterService securityMasterService,
                                              SecurityFundIdentityMapper fundIdentityMapper,
                                              FinancialPresentationPolicyMapper financialPresentationPolicyMapper) {
        return new AssetHomepageService(catalogService, presentationService, companyProfileService,
                financialMetricService, securityMasterService, fundIdentityMapper, financialPresentationPolicyMapper, snapshots);
    }

    @Bean
    CatalogService catalogService(CatalogDao dao) {
        return new CatalogService(dao);
    }
}
