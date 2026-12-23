package dev.tutorial.finance.category;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.util.List;
import java.util.UUID;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/categories")
public class CategoryController {
    private final CategoryRepository categories;

    CategoryController(CategoryRepository categories) {
        this.categories = categories;
    }

    public record Request(
        @NotBlank
        @Size(max = 80)
        String name
    ) { }

    public record Response(UUID id, String name) {
        static Response from(Category category) {
            return new Response(category.getId(), category.getName());
        }
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    Response create(@Valid @RequestBody Request body, Authentication authentication) {
        try {

            var category = new Category(authentication.getName(), body.name().trim());

            return Response.from(categories.saveAndFlush(category));
        } catch (DataIntegrityViolationException duplicate) {

            throw new ResponseStatusException(HttpStatus.CONFLICT, "Category already exists");
        }
    }

    @GetMapping
    List<Response> list(Authentication authentication) {
        return categories.findByOwnerIdOrderByName(authentication.getName()).stream()
            .map(Response::from)
            .toList();
    }
}
