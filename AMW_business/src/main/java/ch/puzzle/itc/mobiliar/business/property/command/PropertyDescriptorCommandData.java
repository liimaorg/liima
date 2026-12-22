package ch.puzzle.itc.mobiliar.business.property.command;

import java.util.List;

public interface PropertyDescriptorCommandData {
    String getName();
    String getDisplayName();
    String getValidationRegex();
    boolean isNullable();
    boolean isOptional();
    boolean isEncrypted();
    String getMik();
    String getDefaultValue();
    String getExampleValue();
    String getComment();
    /** Id of the property type, null for a custom property */
    Integer getPropertyTypeId();
    List<String> getPropertyTags();
    boolean isForResource();
    Integer getResourceId();
    Integer getResourceTypeId();
}
