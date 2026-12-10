package net.cyperia.commons.common.config.document;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.List;
import org.junit.jupiter.api.Test;

class BsonDocumentTest {

  @Test
  void missingStringListIsEmpty() {
    assertEquals(List.of(), new BsonDocument(new org.bson.Document()).getStringList("colors"));
  }

  @Test
  void stringListIsRead() {
    org.bson.Document bson = new org.bson.Document("colors", List.of("#FF8800", "red"));
    assertEquals(List.of("#FF8800", "red"), new BsonDocument(bson).getStringList("colors"));
  }

}
