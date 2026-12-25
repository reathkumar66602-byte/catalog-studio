-- Step-by-step Optional bill lock and key rotation for support chat.

UPDATE support_knowledge_articles
SET
    title = 'How Catalog Studio protects store data and bill lock',
    summary = 'Passwords are hashed. Bank, PAN, and marketplace secrets are encrypted. Optional bill lock hides totals until the owner enters the key. Rotate the key after it is shared, recovered, or used in a support grant.',
    body = $kb$Catalog Studio does not use HashiCorp Vault.

Account locks
1. Login password is stored with BCrypt hashing. Staff cannot read the original password.
2. PAN, bank account, and buyer refund account are encrypted. Admin screens show only a masked bank account.
3. Marketplace secrets are encrypted with the seller key, separate from the login password key.

Optional bill lock — turn on
Bill lock is optional. Turn it on only if you want bill and khata totals hidden until you enter a key. Checkout still works while locked.
1. Sign in as the store owner and open Settings → Data security (/settings/security).
2. In Optional bill lock, tap Turn on bill lock.
3. Catalog Studio shows the store bill key once, plus recovery codes. Copy both and save them offline. Catalog Studio cannot show them again.
4. If you leave before confirm, the old key is not shown again. Tap Create a new key before confirm, then save the new key and codes.
5. Tick I saved the store bill key and recovery codes offline.
6. Paste the bill key to confirm. This only checks that you copied the same key. It does not give the key to Catalog Studio staff.
7. Tap Confirm and seal bills. Existing bill and khata totals stay hidden until the key is entered.
8. To prove the lock: tap Lock bills now, then open Supplier → Bills. Totals should ask for the key.
9. To open bills, PDF, Excel, or GSTR-1: enter the store bill key and tap Unlock bills. After billing work, tap Lock bills now.

If you lose the bill key
1. If a recovery code is still unused, enter it and tap Use recovery code. Then rotate the key immediately.
2. If the key and every recovery code are lost after confirm, Catalog Studio cannot restore sealed bill or khata totals.

How to rotate the store bill key
Rotate when the key was shared, a recovery code was used, a support grant was used, or the page says Rotate the store bill key now.
1. Open Settings → Data security.
2. If bills are locked, unlock with the current key. If the key is lost, use a recovery code first.
3. Tap Key options.
4. If you still have the current key, paste it in Current store bill key.
5. After recovery, if the store is still unlocked, tap Rotate key. The lost key is not required.
6. Tap Rotate key. Catalog Studio shows a new key and new recovery codes once. Save them offline.
7. The old key and old recovery codes stop working at once.

Support can explain these steps. Support cannot open sealed totals unless the owner creates a 2-hour support grant. After support finishes, rotate the key. Never paste a password, OTP, or bill key in chat.$kb$,
    tags = 'security,encrypt,encryption,password,bank,pan,marketplace,store data,refund,vault,bill key,bill lock,rotate key,recovery code,hashicorp',
    active = TRUE,
    verified = TRUE
WHERE slug LIKE 'store-data-security%';
