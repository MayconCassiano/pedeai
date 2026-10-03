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
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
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
        Category category = categoryRepository.findById(id)
                .orElseThrow(() -> new ApiException(404, "Categoria não encontrada"));
        for (Extra extra : extraRepository.findByCategory_Id(id)) {
            deleteExtra(extra.getId());
        }
        for (Product product : productRepository.findByCategoryIdOrderBySortOrderAscIdAsc(id)) {
            deleteProduct(product.getId());
        }
        categoryRepository.delete(category);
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
        p.setName(WhatsAppMessageBuilder.visibleText(name));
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
        p.setName(WhatsAppMessageBuilder.visibleText(name));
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

    public Product getProduct(Long id) {
        return productRepository.findById(id).orElseThrow(() -> new ApiException(404, "Produto não encontrado"));
    }

    public void setImage(Long id, String filename) {
        Product p = getProduct(id);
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
            if (!sameCategory(product, extra)) {
                throw new ApiException(400, "Adicional incompatível com a categoria do produto");
            }
            productExtraRepository.save(new ProductExtra(product, extra));
        }
    }

    public List<Extra> extrasForProduct(Product product) {
        if (product == null || product.getCategory() == null) {
            return List.of();
        }
        List<ProductExtra> links = productExtraRepository.findByProductId(product.getId());
        List<Extra> linked = links.stream().map(ProductExtra::getExtra).toList();
        List<Extra> all = linked.isEmpty() ? extraRepository.findAll() : List.of();
        return CatalogExtrasResolver.extrasForProduct(product, all, linked);
    }

    public boolean isExtraAllowed(Product product, Extra extra) {
        if (product == null || extra == null || !extra.isAvailable() || !extra.isActive()) {
            return false;
        }
        if (!sameCategory(product, extra)) {
            return false;
        }
        List<ProductExtra> links = productExtraRepository.findByProductId(product.getId());
        if (links.isEmpty()) {
            return true;
        }
        return links.stream().anyMatch(link -> link.getExtra().getId().equals(extra.getId()));
    }

    private static boolean sameCategory(Product product, Extra extra) {
        return product.getCategory() != null
                && extra.getCategory() != null
                && Objects.equals(product.getCategory().getId(), extra.getCategory().getId());
    }

    public List<Long> extraIdsForProduct(Long productId) {
        return extraIdsByProductIds(List.of(productId)).getOrDefault(productId, List.of());
    }

    public Map<Long, List<Long>> extraIdsByProductIds(Collection<Long> productIds) {
        if (productIds == null || productIds.isEmpty()) {
            return Map.of();
        }
        Map<Long, List<Long>> ids = new HashMap<>();
        for (ProductExtra link : productExtraRepository.findByProductIdIn(productIds)) {
            ids.computeIfAbsent(link.getId().getProductId(), ignored -> new ArrayList<>())
                    .add(link.getExtra().getId());
        }
        return ids;
    }

    public List<Extra> extras() {
        return extraRepository.findAllWithCategory();
    }

    public Extra createExtra(String name, BigDecimal price, boolean available, boolean active) {
        return createExtra(name, price, available, active, null);
    }

    public Extra createExtra(String name, BigDecimal price, boolean available, boolean active, Long categoryId) {
        Extra e = new Extra();
        e.setName(name);
        e.setPrice(price);
        e.setAvailable(available);
        e.setActive(active);
        e.setCategory(requireCategory(categoryId));
        return extraRepository.save(e);
    }

    public Extra updateExtra(Long id, String name, BigDecimal price, boolean available, boolean active) {
        return updateExtra(id, name, price, available, active, null);
    }

    public Extra updateExtra(Long id, String name, BigDecimal price, boolean available, boolean active, Long categoryId) {
        Extra e = extraRepository.findById(id).orElseThrow(() -> new ApiException(404, "Adicional não encontrado"));
        e.setName(name);
        e.setPrice(price);
        e.setAvailable(available);
        e.setActive(active);
        if (categoryId != null) {
            e.setCategory(requireCategory(categoryId));
        } else if (e.getCategory() == null) {
            e.setCategory(requireCategory(null));
        }
        return e;
    }

    private Category requireCategory(Long categoryId) {
        if (categoryId != null) {
            return categoryRepository.findById(categoryId)
                    .orElseThrow(() -> new ApiException(400, "Categoria inválida"));
        }
        return categoryRepository.findAllByOrderBySortOrderAscIdAsc().stream()
                .findFirst()
                .orElseThrow(() -> new ApiException(400, "Informe a categoria do adicional"));
    }

    public void deleteExtra(Long id) {
        extraRepository.deleteById(id);
    }
}
