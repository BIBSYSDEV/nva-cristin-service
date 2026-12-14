package no.unit.nva.clinicaltrial.rest.model;

import com.fasterxml.jackson.annotation.JsonTypeInfo;
import com.fasterxml.jackson.annotation.JsonTypeInfo.Id;
import com.fasterxml.jackson.annotation.JsonTypeName;
import java.net.URI;
import java.util.Map;

@JsonTypeInfo(use = Id.NAME, property = "type")
@JsonTypeName("Organization")
public record OrganizationResponse(
    URI id, Map<String, String> labels, String acronym, String country) {}
