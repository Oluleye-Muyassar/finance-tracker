package dev.tutorial.finance.transaction;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

interface TransactionRepository
        extends JpaRepository<Transaction, UUID>,
                JpaSpecificationExecutor<Transaction> {

    Page<Transaction> findByOwnerId(String ownerId, Pageable pageable);

    @Query("""
        select t from Transaction t
        left join fetch t.category
        where t.id = :id and t.ownerId = :ownerId
        """)
    Optional<Transaction> findDetail(
        @Param("id") UUID id,
        @Param("ownerId") String ownerId);

    @Query("""
        select t.currency as currency, sum(t.amount) as total
        from Transaction t
        where t.ownerId = :ownerId
        group by t.currency
        """)
    List<CurrencyTotal> totals(@Param("ownerId") String ownerId);

    interface CurrencyTotal {
        String getCurrency();
        BigDecimal getTotal();
    }
}
