package no.unit.nva.cristin.persistence.dao;

import static no.unit.nva.commons.json.JsonUtils.dtoObjectMapper;
import static no.unit.nva.cristin.persistence.dao.TableAttributes.KEY_SEPARATOR;
import static no.unit.nva.cristin.persistence.dao.TableAttributes.PARTITION_KEY;
import static no.unit.nva.cristin.persistence.dao.TableAttributes.SORT_KEY;
import static nva.commons.core.attempt.Try.attempt;

import com.fasterxml.jackson.annotation.JsonSubTypes;
import com.fasterxml.jackson.annotation.JsonSubTypes.Type;
import com.fasterxml.jackson.annotation.JsonTypeInfo;
import com.fasterxml.jackson.annotation.JsonTypeInfo.Id;
import com.fasterxml.jackson.databind.JavaType;
import java.time.Instant;
import no.unit.nva.identifiers.ProjectIdentifier;
import software.amazon.awssdk.enhanced.dynamodb.AttributeValueType;
import software.amazon.awssdk.enhanced.dynamodb.Key;
import software.amazon.awssdk.enhanced.dynamodb.TableMetadata;
import software.amazon.awssdk.enhanced.dynamodb.document.DocumentTableSchema;
import software.amazon.awssdk.enhanced.dynamodb.document.EnhancedDocument;

@JsonTypeInfo(use = Id.NAME, property = TableAttributes.TYPE_ATTRIBUTE)
@JsonSubTypes({
  @Type(ClinicalTrialDao.class),
  @Type(PeriodDao.class),
  @Type(ProjectApprovalsDao.class),
  @Type(SubmissionDao.class)
})
public sealed interface Dao permits VersionDao, VersionedDao {

  String PROJECT_KEY_PREFIX = "PROJECT" + KEY_SEPARATOR;
  String ITEM_NOT_MAPPABLE = "Item is not mappable";

  DocumentTableSchema SCHEMA =
      DocumentTableSchema.builder()
          .addIndexPartitionKey(
              TableMetadata.primaryIndexName(), PARTITION_KEY, AttributeValueType.S)
          .addIndexSortKey(TableMetadata.primaryIndexName(), SORT_KEY, AttributeValueType.S)
          .build();

  String partitionKey();

  String sortKey();

  Instant modifiedDate();

  default EnhancedDocument toDocument() {
    var json =
        attempt(() -> dtoObjectMapper.writeValueAsString(this))
            .orElseThrow(
                failure -> new IllegalStateException(ITEM_NOT_MAPPABLE, failure.getException()));
    return EnhancedDocument.fromJson(json);
  }

  static Key projectPartition(ProjectIdentifier projectIdentifier) {
    return Key.builder().partitionValue(projectKeyOf(projectIdentifier)).build();
  }

  static String projectKeyOf(ProjectIdentifier projectIdentifier) {
    return PROJECT_KEY_PREFIX + projectIdentifier.value();
  }

  static ProjectIdentifier projectIdentifierOf(String partitionKey) {
    return ProjectIdentifier.fromValue(partitionKey.substring(PROJECT_KEY_PREFIX.length()));
  }

  static <D> D fromDocument(EnhancedDocument document, Class<D> daoType) {
    return fromDocument(document, dtoObjectMapper.getTypeFactory().constructType(daoType));
  }

  static <D> D fromDocument(EnhancedDocument document, Class<?> daoType, Class<?> entityType) {
    return fromDocument(
        document, dtoObjectMapper.getTypeFactory().constructParametricType(daoType, entityType));
  }

  private static <D> D fromDocument(EnhancedDocument document, JavaType daoType) {
    return attempt(() -> dtoObjectMapper.<D>readValue(document.toJson(), daoType))
        .orElseThrow(
            failure -> new IllegalStateException(ITEM_NOT_MAPPABLE, failure.getException()));
  }
}
