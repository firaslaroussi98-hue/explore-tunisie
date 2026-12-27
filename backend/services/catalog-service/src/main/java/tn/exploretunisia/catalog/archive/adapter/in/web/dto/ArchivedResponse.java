package tn.exploretunisia.catalog.archive.adapter.in.web.dto;

import java.time.LocalDate;
import java.util.UUID;

/** @param address the end of the address of its page */
public record ArchivedResponse(UUID id, String address, String nameFr, String nameAr, String nameEn, LocalDate validFrom, LocalDate validTo) {
}
