import { detectLocale, translate, type LocaleCode } from "../i18n/catalog";

export function isStaff(role?: string | null) {
  return role === "ADMIN" || role === "SUPERADMIN";
}

export function isSuperAdmin(role?: string | null) {
  return role === "SUPERADMIN";
}

export function isWorkspaceUser(role?: string | null) {
  return role === "USER" || role === "SELLER" || role === "TEAM_MEMBER" || !role;
}

export function hasFeature(
  user: { role?: string; enabledFeatures?: string[] } | null | undefined,
  feature: string,
) {
  if (!user) return false;
  if (isStaff(user.role)) return true;
  if (!user.enabledFeatures) return true;
  return user.enabledFeatures.includes(feature);
}

/** After login, land in the workspace so sellers can see Live Stock, videos, and orders. */
export function postAuthDestination(
  user: { role?: string | null; requiresRecharge?: boolean } | null | undefined,
  fallback = "/dashboard",
) {
  if (!user) return fallback;
  return fallback;
}

/**
 * After login, invited USER accounts may still need a store lookup so seat
 * sessions stay inside the store workspace.
 */
export async function resolvePostAuthDestination(
  user: { role?: string | null; requiresRecharge?: boolean } | null | undefined,
  fallback = "/dashboard",
) {
  const dest = postAuthDestination(user, fallback);
  if (!user || user.role === "TEAM_MEMBER") {
    return dest;
  }
  try {
    const { api } = await import("../api/client");
    const { markStoreSeatSession } = await import("../features/wholesale/wholesale");
    const store = (await api.get("/wholesale/supplier/store")).data.data as
      | { memberRole?: string | null }
      | undefined;
    if (store?.memberRole && store.memberRole !== "OWNER") {
      markStoreSeatSession(true);
    }
  } catch {
    /* Seller workspace stays the landing page when the account is not a store seat. */
  }
  return dest;
}

export function roleLabel(role?: string | null, locale?: LocaleCode) {
  const loc = locale ?? detectLocale();
  if (role === "SUPERADMIN") return translate(loc, "role.superAdmin");
  if (role === "ADMIN") return translate(loc, "role.admin");
  return translate(loc, "role.user");
}
