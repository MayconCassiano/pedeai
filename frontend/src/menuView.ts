export type MenuCategoryId = number | "all";
export type MenuProductLayout = "carousel" | "grid";

export function showMenuBack(categoryId: MenuCategoryId): boolean {
  return categoryId !== "all";
}

export function menuProductLayout(categoryId: MenuCategoryId): MenuProductLayout {
  return categoryId === "all" ? "carousel" : "grid";
}

export function categoryAfterVerMais(targetId: number): MenuCategoryId {
  return targetId;
}

export function categoryAfterVoltar(): MenuCategoryId {
  return "all";
}
