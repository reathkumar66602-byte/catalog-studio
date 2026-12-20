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

/** Store staff created by invite should land in the workspace, not the seller plan page. */
export function postAuthDestination(
  user: { role?: string | null; requiresRecharge?: boolean } | null | undefined,
  fallback = "/dashboard",
) {
  if (!user) return fallback;
  if (user.role === "TEAM_MEMBER") return fallback;
  return user.requiresRecharge ? "/subscription" : fallback;
}

/**
 * After login, invited USER accounts may still need a store lookup.
 * Sellers with requiresRecharge keep the existing Subscription landing.
 */
export async function resolvePostAuthDestination(
  user: { role?: string | null; requiresRecharge?: boolean } | null | undefined,
  fallback = "/dashboard",
) {
  const dest = postAuthDestination(user, fallback);
  if (!user || user.role === "TEAM_MEMBER" || !user.requiresRecharge) {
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
      return fallback;
    }
  } catch {
    /* Keep the seller recharge destination when the account is not a store seat. */
  }
  return dest;
}

export function roleLabel(role?: string | null, locale?: LocaleCode) {
  const loc = locale ?? detectLocale();
  if (role === "SUPERADMIN") return translate(loc, "role.superAdmin");
  if (role === "ADMIN") return translate(loc, "role.admin");
  return translate(loc, "role.user");
}
