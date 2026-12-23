package dev.tutorial.finance.category;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface CategoryRepository extends JpaRepository<Category, UUID> {

    Optional<Category> findByIdAndOwnerId(UUID id, String ownerId);

    List<Category> findByOwnerIdOrderByName(String ownerId);
}
