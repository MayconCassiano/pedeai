package com.hamburgueria.service;

import com.hamburgueria.domain.Category;
import com.hamburgueria.domain.Extra;
import com.hamburgueria.domain.Product;
import com.hamburgueria.domain.ProductExtra;
import com.hamburgueria.domain.Store;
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
    private final StoreContext storeContext;

    public CatalogAdminService(
            CategoryRepository categoryRepository,
            ProductRepository productRepository,
            ExtraRepository extraRepository,
            ProductExtraRepository productExtraRepository,
            StoreContext storeContext) {
        this.categoryRepository = categoryRepository;
        this.productRepository = productRepository;
        this.extraRepository = extraRepository;
        this.productExtraRepository = productExtraRepository;
        this.storeContext = storeContext;
    }

    public List<Category> categories() {
        return categories(legacyStore());
    }

    public List<Category> categories(Store store) {
        return categoryRepository.findByStore_IdOrderBySortOrderAscIdAsc(store.getId());
    }

    public Category createCategory(String name, int sortOrder, boolean active) {
        return createCategory(legacyStore(), name, sortOrder, active);
    }

    public Category createCategory(Store store, String name, int sortOrder, boolean active) {
        Category c = new Category();
        c.setStore(store);
        c.setName(name);
        c.setSortOrder(sortOrder);
        c.setActive(active);
        return categoryRepository.save(c);
    }

    public Category updateCategory(Long id, String name, int sortOrder, boolean active) {
        return updateCategory(legacyStore(), id, name, sortOrder, active);
    }

    public Category updateCategory(Store store, Long id, String name, int sortOrder, boolean active) {
        Category c = requireCategory(store, id, 404, "Categoria não encontrada");
        c.setName(name);
        c.setSortOrder(sortOrder);
        c.setActive(active);
        return c;
    }

    public void deleteCategory(Long id) {
        deleteCategory(legacyStore(), id);
    }

    public void deleteCategory(Store store, Long id) {
        Category category = requireCategory(store, id, 404, "Categoria não encontrada");
        for (Extra extra : extraRepository.findByCategory_Id(id)) {
            deleteExtra(store, extra.getId());
        }
        for (Product product : productRepository.findByCategoryIdOrderBySortOrderAscIdAsc(id)) {
            deleteProduct(store, product.getId());
        }
        categoryRepository.delete(category);
    }

    public List<Product> products() {
        return products(legacyStore());
    }

    public List<Product> products(Store store) {
        return productRepository.findByStore_IdOrderBySortOrderAscIdAsc(store.getId());
    }

    public Product createProduct(
            Long categoryId,
            String name,
            String description,
            BigDecimal price,
            int sortOrder) {
        return createProduct(legacyStore(), categoryId, name, description, price, sortOrder);
    }

    public Product createProduct(
            Store store,
            Long categoryId,
            String name,
            String description,
            BigDecimal price,
            int sortOrder) {
        Category category = requireCategory(store, categoryId, 400, "Categoria inválida");
        Product p = new Product();
        p.setStore(category.getStore());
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
        return updateProduct(legacyStore(), id, categoryId, name, description, price, sortOrder);
    }

    public Product updateProduct(
            Store store,
            Long id,
            Long categoryId,
            String name,
            String description,
            BigDecimal price,
            int sortOrder) {
        Product p = requireProduct(store, id);
        Category category = requireCategory(store, categoryId, 400, "Categoria inválida");
        p.setStore(category.getStore());
        p.setCategory(category);
        p.setName(WhatsAppMessageBuilder.visibleText(name));
        p.setDescription(description);
        p.setPrice(price);
        p.setSortOrder(sortOrder);
        return p;
    }

    public Product setAvailable(Long id, boolean available) {
        return setAvailable(legacyStore(), id, available);
    }

    public Product setAvailable(Store store, Long id, boolean available) {
        Product p = requireProduct(store, id);
        p.setAvailable(available);
        return p;
    }

    public Product getProduct(Long id) {
        return getProduct(legacyStore(), id);
    }

    public Product getProduct(Store store, Long id) {
        return requireProduct(store, id);
    }

    public void setImage(Long id, String filename) {
        setImage(legacyStore(), id, filename);
    }

    public void setImage(Store store, Long id, String filename) {
        Product p = getProduct(store, id);
        p.setImagePath(filename);
    }

    public void deleteProduct(Long id) {
        deleteProduct(legacyStore(), id);
    }

    public void deleteProduct(Store store, Long id) {
        productRepository.delete(requireProduct(store, id));
    }

    @Transactional
    public void setProductExtras(Long productId, List<Long> extraIds) {
        setProductExtras(legacyStore(), productId, extraIds);
    }

    @Transactional
    public void setProductExtras(Store store, Long productId, List<Long> extraIds) {
        Product product = requireProduct(store, productId);
        productExtraRepository.deleteByProductId(productId);
        if (extraIds == null) {
            return;
        }
        for (Long extraId : extraIds) {
            Extra extra = extraRepository.findByIdAndStore_Id(extraId, product.getStore().getId())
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
        List<Extra> all = linked.isEmpty() && product.getStore() != null
                ? extraRepository.findByStore_Id(product.getStore().getId())
                : List.of();
        return CatalogExtrasResolver.extrasForProduct(product, all, linked);
    }

    public boolean isExtraAllowed(Product product, Extra extra) {
        if (product == null || extra == null || !extra.isAvailable() || !extra.isActive()) {
            return false;
        }
        if (!sameStore(product.getStore(), extra.getStore()) || !sameCategory(product, extra)) {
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
        return extras(legacyStore());
    }

    public List<Extra> extras(Store store) {
        return extraRepository.findAllWithCategoryByStoreId(store.getId());
    }

    public Extra createExtra(String name, BigDecimal price, boolean available, boolean active) {
        return createExtra(name, price, available, active, null);
    }

    public Extra createExtra(String name, BigDecimal price, boolean available, boolean active, Long categoryId) {
        return createExtra(legacyStore(), name, price, available, active, categoryId);
    }

    public Extra createExtra(
            Store store, String name, BigDecimal price, boolean available, boolean active, Long categoryId) {
        Extra e = new Extra();
        e.setName(name);
        e.setPrice(price);
        e.setAvailable(available);
        e.setActive(active);
        Category category = requireExtraCategory(store, categoryId);
        e.setCategory(category);
        e.setStore(category.getStore());
        return extraRepository.save(e);
    }

    public Extra updateExtra(Long id, String name, BigDecimal price, boolean available, boolean active) {
        return updateExtra(id, name, price, available, active, null);
    }

    public Extra updateExtra(Long id, String name, BigDecimal price, boolean available, boolean active, Long categoryId) {
        return updateExtra(legacyStore(), id, name, price, available, active, categoryId);
    }

    public Extra updateExtra(
            Store store, Long id, String name, BigDecimal price, boolean available, boolean active, Long categoryId) {
        Extra e = requireExtra(store, id);
        e.setName(name);
        e.setPrice(price);
        e.setAvailable(available);
        e.setActive(active);
        if (categoryId != null) {
            Category category = requireExtraCategory(store, categoryId);
            e.setCategory(category);
            e.setStore(category.getStore());
        } else if (e.getCategory() == null) {
            Category category = requireExtraCategory(store, null);
            e.setCategory(category);
            e.setStore(category.getStore());
        }
        return e;
    }

    public void deleteExtra(Long id) {
        deleteExtra(legacyStore(), id);
    }

    public void deleteExtra(Store store, Long id) {
        extraRepository.delete(requireExtra(store, id));
    }

    private Category requireExtraCategory(Store store, Long categoryId) {
        if (categoryId != null) {
            return requireCategory(store, categoryId, 400, "Categoria inválida");
        }
        return categoryRepository.findByStore_IdOrderBySortOrderAscIdAsc(store.getId()).stream()
                .findFirst()
                .orElseThrow(() -> new ApiException(400, "Informe a categoria do adicional"));
    }

    private Store legacyStore() {
        return storeContext.requireLegacyStore();
    }

    private Category requireCategory(Store store, Long id, int status, String message) {
        Category category = categoryRepository.findById(id)
                .orElseThrow(() -> new ApiException(status, message));
        if (!sameStore(store, category.getStore())) {
            throw new ApiException(status, message);
        }
        return category;
    }

    private Product requireProduct(Store store, Long id) {
        Product product = productRepository.findById(id)
                .orElseThrow(() -> new ApiException(404, "Produto não encontrado"));
        if (!sameStore(store, product.getStore())) {
            throw new ApiException(404, "Produto não encontrado");
        }
        return product;
    }

    private Extra requireExtra(Store store, Long id) {
        Extra extra = extraRepository.findById(id)
                .orElseThrow(() -> new ApiException(404, "Adicional não encontrado"));
        if (!sameStore(store, extra.getStore())) {
            throw new ApiException(404, "Adicional não encontrado");
        }
        return extra;
    }

    private static boolean sameStore(Store expected, Store actual) {
        return expected != null
                && actual != null
                && expected.getId() != null
                && expected.getId().equals(actual.getId());
    }
}
