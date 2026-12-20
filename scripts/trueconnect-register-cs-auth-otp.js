/**
 * Paste into DevTools Console on https://trueconnect.jio.com while logged in
 * (dashboard shows Welcome + PE ID). Registers dedicated SMS OTP DLT template CS_AUTH_OTP.
 *
 * Matches catalog-studio-backend otp-body-template + CATALOGSTUDIO_SMS_CONTENT_PREFIX.
 * Approved TE (2026-12-16): 1277179734207707151 — set CATALOGSTUDIO_SMS_TEMPLATE_KEY_OTP to that.
 * Route: Service Inferred (non-bank OTP), category Communication/Broadcasting/IT (6), header CTLGST.
 */
(async () => {
  const token = sessionStorage.getItem("jwt") || sessionStorage.getItem("AUTH_TOKEN");
  const peid = sessionStorage.getItem("ENTITY_ID") || "1201179605605533525";
  if (!token) {
    console.error("Not logged in. Open TrueConnect dashboard first, then run this again.");
    return;
  }

  const h = {
    access_token: token,
    Accept: "application/json",
    "Content-Type": "application/json",
  };

  const tcont =
    "SHRITAJI - Catalog Studio: Your Catalog Studio verification code is {#number#}. Valid for {#number#} minutes. Do not share with anyone.";
  const samplecontent =
    "SHRITAJI - Catalog Studio: Your Catalog Studio verification code is 482910. Valid for 10 minutes. Do not share with anyone.";

  const jsonblob = {
    peid,
    cli: ["CTLGST"],
    tname: "CS_AUTH_OTP",
    ttyp: "CTSMS",
    vars: 2,
    ctyp: "SI",
    ctgr: "6",
    tcont,
    samplecontent,
  };

  const reg = await fetch("https://trueconnect.jio.com/tcapi/V2/template-registration", {
    method: "POST",
    headers: h,
    body: JSON.stringify({ jsonblob }),
  });
  const regBody = await reg.text();
  console.log("Registration:", reg.status, regBody);

  const types = ["SI", "P", "T", "S"];
  const tabs = ["R", "A", "C"];
  const listings = [];
  for (const typ of types) {
    for (const tab of tabs) {
      const url = `https://trueconnect.jio.com/tcapi/QueryTemplatePaging/${peid}/${tab}/${typ}?from=0&size=30`;
      const res = await fetch(url, { headers: h });
      const text = await res.text();
      const hit = /CS_AUTH_OTP|CS_PROMO_PRODUCT/i.test(text);
      if (hit || (typ === "I" && tab === "R")) {
        listings.push({ tab, typ, status: res.status, preview: text.slice(0, 1200) });
      }
    }
  }
  console.log("Listings (OTP/promo hits):", listings);
  return { reg: { status: reg.status, body: regBody }, listings };
})();