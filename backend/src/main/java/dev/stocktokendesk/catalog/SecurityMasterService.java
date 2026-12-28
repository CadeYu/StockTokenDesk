package dev.stocktokendesk.catalog;

import java.util.List;
import java.util.Locale;
import java.util.Optional;

final class SecurityMasterService {
    private final SecurityMasterMapper mapper;

    SecurityMasterService(SecurityMasterMapper mapper) {
        this.mapper = mapper;
    }

    List<SecurityMaster> findAll() {
        List<SecurityMaster> result = new java.util.ArrayList<>();
        for (SecurityMasterMapper.Row row : mapper.findAll()) {
            result.add(toSecurityMaster(row));
        }
        return result;
    }

    Optional<SecurityMaster> find(int chainId, String contractAddress) {
        SecurityMasterMapper.Row row = mapper.find(chainId, contractAddress.toLowerCase(Locale.ROOT));
        return Optional.ofNullable(row).map(SecurityMasterService::toSecurityMaster);
    }

    private static SecurityMaster toSecurityMaster(SecurityMasterMapper.Row row) {
        return new SecurityMaster(row.chainId(), row.contractAddress(), row.cik(), row.legalName(), row.sourceName(),
                row.sourceUrl(), Optional.ofNullable(row.observedAt()).map(timestamp -> timestamp.toInstant()).orElse(null),
                SecurityMaster.QualityStatus.valueOf(row.qualityStatus()));
    }
}
