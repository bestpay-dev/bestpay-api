package com.bestpay.global.config;

import org.hibernate.boot.model.FunctionContributions;
import org.hibernate.boot.model.FunctionContributor;
import org.hibernate.type.StandardBasicTypes;

/**
 * JPQL/Criteria에서 MySQL FULLTEXT 검색을 쓰기 위한 함수 등록.
 * <pre>
 * function('match_against', p.name, p.brand, :keyword) > 0
 *   → MATCH(name, brand) AGAINST (? IN BOOLEAN MODE)
 * </pre>
 * META-INF/services/org.hibernate.boot.model.FunctionContributor 로 등록된다.
 */
public class MySqlFunctionContributor implements FunctionContributor {

    @Override
    public void contributeFunctions(FunctionContributions contributions) {
        contributions.getFunctionRegistry().registerPattern(
                "match_against",
                "match(?1, ?2) against (?3 in boolean mode)",
                contributions.getTypeConfiguration().getBasicTypeRegistry().resolve(StandardBasicTypes.DOUBLE));
    }
}
