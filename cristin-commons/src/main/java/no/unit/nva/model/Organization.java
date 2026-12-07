package no.unit.nva.model;

import static java.util.Objects.nonNull;
import static no.unit.nva.cristin.model.JsonPropertyNames.ACRONYM;
import static no.unit.nva.cristin.model.JsonPropertyNames.ACTIVE;
import static no.unit.nva.cristin.model.JsonPropertyNames.CONTEXT;
import static no.unit.nva.cristin.model.JsonPropertyNames.COUNTRY;
import static no.unit.nva.cristin.model.JsonPropertyNames.HAS_PART;
import static no.unit.nva.cristin.model.JsonPropertyNames.ID;
import static no.unit.nva.cristin.model.JsonPropertyNames.LABELS;
import static no.unit.nva.cristin.model.JsonPropertyNames.PART_OF;
import static no.unit.nva.cristin.model.JsonPropertyNames.REPLACED_BY;
import static no.unit.nva.cristin.model.JsonPropertyNames.TYPE;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.annotation.JsonPropertyOrder;
import java.net.URI;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import no.unit.nva.commons.json.JsonSerializable;

@SuppressWarnings({"PMD.LinguisticNaming"})
@JsonPropertyOrder({
  CONTEXT,
  TYPE,
  ID,
  TYPE,
  LABELS,
  ACRONYM,
  COUNTRY,
  ACTIVE,
  REPLACED_BY,
  PART_OF,
  HAS_PART
})
public class Organization implements JsonSerializable {

  public static final String ORGANIZATION_IDENTIFIER_PATTERN = "^(?:[0-9]+\\.){3}[0-9]{1,3}$";
  public static final String ORGANIZATION_CONTEXT =
      "https://bibsysdev.github.io/src/organization-context.json";

  @JsonProperty(TYPE)
  private static final String type = "Organization";

  @JsonProperty(ID)
  private final URI id;

  @JsonPropertyOrder(alphabetic = true)
  @JsonProperty(LABELS)
  private final Map<String, String> labels;

  @JsonProperty(ACRONYM)
  private final String acronym;

  @JsonProperty(PART_OF)
  private final List<Organization> partOf;

  @JsonProperty(HAS_PART)
  private List<Organization> hasPart;

  @JsonProperty(CONTEXT)
  private String context;

  @JsonProperty(COUNTRY)
  private final String country;

  @JsonProperty(ACTIVE)
  private final Boolean active;

  @JsonProperty(REPLACED_BY)
  private final Organization replacedBy;

  /**
   * Construct an Organization from parameters.
   *
   * @param id unique identifier for Organization
   * @param labels of Organization
   * @param acronym shortname for Organization
   * @param partOf Set of organizations this organization is part of
   * @param hasPart sub organizations of this organization
   * @param country country of organization
   * @param active false when the organization is moved or merged
   * @param replacedBy the organization that replaced this organization
   */
  @JsonCreator
  public Organization(
      @JsonProperty(ID) URI id,
      @JsonProperty(LABELS) Map<String, String> labels,
      @JsonProperty(ACRONYM) String acronym,
      @JsonProperty(PART_OF) List<Organization> partOf,
      @JsonProperty(HAS_PART) List<Organization> hasPart,
      @JsonProperty(COUNTRY) String country,
      @JsonProperty(ACTIVE) Boolean active,
      @JsonProperty(REPLACED_BY) Organization replacedBy) {
    this.id = id;
    this.labels = labels;
    this.acronym = acronym;
    this.partOf = partOf;
    this.hasPart = hasPart;
    this.country = country;
    this.active = active;
    this.replacedBy = replacedBy;
  }

  private Organization(Builder builder) {
    this.id = builder.id;
    this.labels = builder.labels;
    this.acronym = builder.acronym;
    this.partOf = builder.partOf;
    this.hasPart = builder.hasPart;
    this.country = builder.country;
    this.active = builder.active;
    this.replacedBy = builder.replacedBy;
  }

  public void setContext(String context) {
    this.context = context;
  }

  public URI getId() {
    return id;
  }

  public String getContext() {
    return context;
  }

  public Map<String, String> getLabels() {
    return labels;
  }

  public String getAcronym() {
    return acronym;
  }

  public List<Organization> getPartOf() {
    return partOf;
  }

  public List<Organization> getHasPart() {
    return hasPart;
  }

  public void setHasPart(List<Organization> hasPart) {
    this.hasPart = hasPart;
  }

  public String getType() {
    return type;
  }

  public String getCountry() {
    return country;
  }

  public Boolean isActive() {
    return active;
  }

  public Organization getReplacedBy() {
    return replacedBy;
  }

  @Override
  public boolean equals(Object o) {
    if (this == o) {
      return true;
    }
    if (!(o instanceof Organization that)) {
      return false;
    }
    return Objects.equals(getId(), that.getId())
        && Objects.equals(getLabels(), that.getLabels())
        && Objects.equals(getAcronym(), that.getAcronym())
        && Objects.equals(getPartOf(), that.getPartOf())
        && Objects.equals(getHasPart(), that.getHasPart())
        && Objects.equals(getCountry(), that.getCountry())
        && Objects.equals(isActive(), that.isActive())
        && Objects.equals(getReplacedBy(), that.getReplacedBy());
  }

  @Override
  public int hashCode() {
    return Objects.hash(
        getId(),
        getLabels(),
        getAcronym(),
        getPartOf(),
        getHasPart(),
        getCountry(),
        isActive(),
        getReplacedBy());
  }

  @Override
  public String toString() {
    return toJsonString();
  }

  public static final class Builder {

    private URI id;
    private Map<String, String> labels;
    private String acronym;
    private List<Organization> partOf;
    private List<Organization> hasPart;
    private String country;
    private Boolean active;
    private Organization replacedBy;

    public Builder withId(URI id) {
      this.id = id;
      return this;
    }

    public Builder withLabels(Map<String, String> labels) {
      this.labels = labels;
      return this;
    }

    public Builder withAcronym(String acronym) {
      this.acronym = acronym;
      return this;
    }

    public Builder withPartOf(Collection<Organization> partOf) {
      if (nonNull(partOf)) {
        this.partOf = new ArrayList<>(partOf);
      }
      return this;
    }

    public Builder withHasPart(Collection<Organization> hasPart) {
      if (nonNull(hasPart)) {
        this.hasPart = new ArrayList<>(hasPart);
      }
      return this;
    }

    public Builder withCountry(String country) {
      this.country = country;
      return this;
    }

    public Builder withActive(Boolean active) {
      this.active = active;
      return this;
    }

    public Builder withReplacedBy(Organization replacedBy) {
      this.replacedBy = replacedBy;
      return this;
    }

    public Organization build() {
      return new Organization(this);
    }
  }
}
