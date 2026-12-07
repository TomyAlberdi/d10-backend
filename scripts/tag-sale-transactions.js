/*
 * Puts the "Venta" tag on the sale payments recorded before transaction tags
 * existed.
 *
 * Since tags were added, every payment a sale records (an IN transaction with
 * an invoiceId) is created with the sale tag; refunds (OUT) are not tagged.
 * Older payments carry no tags, so filtering the transactions list by "Venta"
 * would miss them. Refunds and manual transactions are left alone.
 *
 * The sale tag is the transaction_tags document with _id "SALE_TAG". The
 * backend creates it the first time it is needed; the script creates it too
 * if it is missing, and never renames it.
 *
 * Usage:
 *   mongosh "<connection-string>" --file tag-sale-transactions.js
 *
 * Run it once per database (d10-olavarria, d10-tandil, ...): the target
 * database is the one of the connection string. Run it AFTER the new backend
 * is deployed, so no sale recorded by the old one is left untagged.
 *
 * Re-running is safe: payments that already have the tag are skipped.
 *
 * Rollback (also takes the tag off payments recorded by the new backend):
 *   db.cash_register_transactions.updateMany({}, { $pull: { tagIds: "SALE_TAG" } });
 */

// ---------------------------------------------------------------------------
// Options
// ---------------------------------------------------------------------------

/** true = report only, nothing is written. Set to false to actually migrate. */
const DRY_RUN = true;

/** Same values as TransactionTag.SALE_TAG_ID / SALE_TAG_NAME in the backend. */
const SALE_TAG_ID = "SALE_TAG";
const SALE_TAG_NAME = "Venta";

// ---------------------------------------------------------------------------
// Migration
// ---------------------------------------------------------------------------

print(`Base de datos: ${db.getName()}${DRY_RUN ? "  (DRY RUN, no se escribe nada)" : ""}`);

const saleTag = db.transaction_tags.findOne({ _id: SALE_TAG_ID });
print(
  saleTag
    ? `Etiqueta de ventas: "${saleTag.name}".`
    : `La etiqueta de ventas no existe; se crea como "${SALE_TAG_NAME}".`,
);

const salePayment = { invoiceId: { $nin: [null, ""] }, type: "IN" };
const untagged = { ...salePayment, tagIds: { $ne: SALE_TAG_ID } };
const salePayments = db.cash_register_transactions.countDocuments(salePayment);
const toTag = db.cash_register_transactions.countDocuments(untagged);

print("");
print(`Cobros de ventas: ${salePayments}. Sin la etiqueta: ${toTag}.`);

if (DRY_RUN || (toTag === 0 && saleTag)) {
  print("");
  print(DRY_RUN ? "DRY RUN: no se escribió nada." : "Nada para etiquetar.");
  quit(0);
}

if (!saleTag) {
  // Upsert so a tag created by the backend meanwhile is kept as is.
  db.transaction_tags.updateOne(
    { _id: SALE_TAG_ID },
    { $setOnInsert: { name: SALE_TAG_NAME, _class: "d10.backend.Model.TransactionTag" } },
    { upsert: true },
  );
}

const result = db.cash_register_transactions.updateMany(untagged, {
  $addToSet: { tagIds: SALE_TAG_ID },
});

print("");
print(`Listo: ${result.modifiedCount} cobro(s) etiquetado(s).`);
