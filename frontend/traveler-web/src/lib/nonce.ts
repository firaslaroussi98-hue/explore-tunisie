import { createContext, useContext } from 'react';

const Nonce = createContext<string | undefined>(undefined);

export const NonceProvider = Nonce.Provider;

/** The number that allows our own inline scripts on this one page. Browsers hide it from scripts, so it is empty there. */
export const useNonce = () => useContext(Nonce);
