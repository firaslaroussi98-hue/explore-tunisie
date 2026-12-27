const text = (name: string) => process.env[name]?.trim() || undefined;

/** Who answers for the site. server.mjs refuses to start in production while something of this is missing, except the phone. */
export const owner = () => ({
  name: text('OWNER_NAME'),
  address: text('OWNER_ADDRESS'),
  registration: text('OWNER_REGISTRATION'),
  email: text('CONTACT_EMAIL'),
  phone: text('CONTACT_PHONE'),
});

/** The day on which the lawyer approved the terms and the privacy text. Without it both say that they are a draft. */
export const legalTextsApproved = () => text('LEGAL_TEXTS_APPROVED');
