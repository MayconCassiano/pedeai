package com.hamburgueria.service;

import com.hamburgueria.domain.Category;
import com.hamburgueria.domain.Extra;
import com.hamburgueria.domain.Product;
import com.hamburgueria.domain.ProductExtra;
import com.hamburgueria.repository.CategoryRepository;
import com.hamburgueria.repository.ExtraRepository;
import com.hamburgueria.repository.ProductExtraRepository;
import com.hamburgueria.repository.ProductRepository;
import com.hamburgueria.web.ApiException;
import java.math.BigDecimal;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
public class CatalogAdminService {

    private final CategoryRepository categoryRepository;
    private final ProductRepository productRepository;
    private final ExtraRepository extraRepository;
    private final ProductExtraRepository productExtraRepository;

    public CatalogAdminService(
            CategoryRepository categoryRepository,
            ProductRepository productRepository,
            ExtraRepository extraRepository,
            ProductExtraRepository productExtraRepository) {
        this.categoryRepository = categoryRepository;
        this.productRepository = productRepository;
        this.extraRepository = extraRepository;
        this.productExtraRepository = productExtraRepository;
    }

    public List<Category> categories() {
        return categoryRepository.findAllByOrderBySortOrderAscIdAsc();
    }

    public Category createCategory(String name, int sortOrder, boolean active) {
        Category c = new Category();
        c.setName(name);
        c.setSortOrder(sortOrder);
        c.setActive(active);
        return categoryRepository.save(c);
    }

    public Category updateCategory(Long id, String name, int sortOrder, boolean active) {
        Category c = categoryRepository.findById(id).orElseThrow(() -> new ApiException(404, "Categoria não encontrada"));
        c.setName(name);
        c.setSortOrder(sortOrder);
        c.setActive(active);
        return c;
    }

    public void deleteCategory(Long id) {
        if (!productRepository.findByCategoryIdOrderBySortOrderAscIdAsc(id).isEmpty()) {
            throw new ApiException(400, "Categoria possui produtos");
        }
        categoryRepository.deleteById(id);
    }

    public List<Product> products() {
        return productRepository.findAll();
    }

    public Product createProduct(
            Long categoryId,
            String name,
            String description,
            BigDecimal price,
            int sortOrder) {
        Category category = categoryRepository.findById(categoryId)
                .orElseThrow(() -> new ApiException(400, "Categoria inválida"));
        Product p = new Product();
        p.setCategory(category);
        p.setName(name);
        p.setDescription(description);
        p.setPrice(price);
        p.setAvailable(true);
        p.setSortOrder(sortOrder);
        return productRepository.save(p);
    }

    public Product updateProduct(
            Long id,
            Long categoryId,
            String name,
            String description,
            BigDecimal price,
            int sortOrder) {
        Product p = productRepository.findById(id).orElseThrow(() -> new ApiException(404, "Produto não encontrado"));
        Category category = categoryRepository.findById(categoryId)
                .orElseThrow(() -> new ApiException(400, "Categoria inválida"));
        p.setCategory(category);
        p.setName(name);
        p.setDescription(description);
        p.setPrice(price);
        p.setSortOrder(sortOrder);
        return p;
    }

    public Product setAvailable(Long id, boolean available) {
        Product p = productRepository.findById(id).orElseThrow(() -> new ApiException(404, "Produto não encontrado"));
        p.setAvailable(available);
        return p;
    }

    public void setImage(Long id, String filename) {
        Product p = productRepository.findById(id).orElseThrow(() -> new ApiException(404, "Produto não encontrado"));
        p.setImagePath(filename);
    }

    public void deleteProduct(Long id) {
        productRepository.deleteById(id);
    }

    @Transactional
    public void setProductExtras(Long productId, List<Long> extraIds) {
        Product product = productRepository.findById(productId)
                .orElseThrow(() -> new ApiException(404, "Produto não encontrado"));
        productExtraRepository.deleteByProductId(productId);
        if (extraIds == null) {
            return;
        }
        for (Long extraId : extraIds) {
            Extra extra = extraRepository.findById(extraId)
                    .orElseThrow(() -> new ApiException(400, "Adicional inválido"));
            productExtraRepository.save(new ProductExtra(product, extra));
        }
    }

    public List<Long> extraIdsForProduct(Long productId) {
        return productExtraRepository.findByProductId(productId).stream()
                .map(pe -> pe.getExtra().getId())
                .toList();
    }

    public List<Extra> extras() {
        return extraRepository.findAll();
    }

    public Extra createExtra(String name, BigDecimal price, boolean available, boolean active) {
        Extra e = new Extra();
        e.setName(name);
        e.setPrice(price);
        e.setAvailable(available);
        e.setActive(active);
        return extraRepository.save(e);
    }

    public Extra updateExtra(Long id, String name, BigDecimal price, boolean available, boolean active) {
        Extra e = extraRepository.findById(id).orElseThrow(() -> new ApiException(404, "Adicional não encontrado"));
        e.setName(name);
        e.setPrice(price);
        e.setAvailable(available);
        e.setActive(active);
        return e;
    }

    public void deleteExtra(Long id) {
        extraRepository.deleteById(id);
    }
}
