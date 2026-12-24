/*
 * AMW - Automated Middleware allows you to manage the configurations of
 * your Java EE applications on an unlimited number of different environments
 * with various versions, including the automated deployment of those apps.
 * Copyright (C) 2013-2016 by Puzzle ITC
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU Affero General Public License as
 * published by the Free Software Foundation, either version 3 of the
 * License, or (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU Affero General Public License for more details.
 *
 * You should have received a copy of the GNU Affero General Public License
 * along with this program.  If not, see <http://www.gnu.org/licenses/>.
 */

package ch.mobi.itc.mobiliar.rest.dtos;

import ch.puzzle.itc.mobiliar.business.property.control.PropertyEditingService;
import ch.puzzle.itc.mobiliar.business.property.entity.ResourceEditProperty;
import lombok.Data;
import lombok.NoArgsConstructor;

import javax.xml.bind.annotation.XmlAccessType;
import javax.xml.bind.annotation.XmlAccessorType;
import javax.xml.bind.annotation.XmlRootElement;
import java.util.List;
import java.util.stream.Collectors;

@XmlRootElement(name = "property")
@XmlAccessorType(XmlAccessType.FIELD)
@Data
@NoArgsConstructor
public class PropertyExtendedDTO {

    private String name;
    private String value;
    private String replacedValue;
    private String generalComment;
    private String valueComment;
    private String context;
    private String displayName;
    private String validationRegex;
    private Boolean encrypted;
    private Boolean nullable;
    private Boolean optional;
    private String defaultValue;
    private String exampleValue;
    private String mik;
    private String propertyDescriptorOrigin;
    private Integer descriptorId;
    private Integer cardinality;
    private Boolean definedInContext;
    private String originOfValue;
    private List<PropertyOverwriteInfoDTO> overwriteInfos;

    public PropertyExtendedDTO(ResourceEditProperty property, String context, Integer contextId, List<PropertyEditingService.DifferingProperty> propertyDiffs) {
        this.name = property.getTechnicalKey();
        this.value = property.getDecryptedPropertyValue() != null ? property.getDecryptedPropertyValue() : property.getDefaultValue();
        this.replacedValue = property.getReplacedValue();
        this.generalComment = property.getPropertyComment();
        this.context = context;
        this.displayName = property.getDisplayName();
        this.validationRegex = property.getValidationLogic();
        this.encrypted = property.isEncrypted();
        this.nullable = property.isNullable();
        this.optional = property.isOptional();
        this.defaultValue = property.getDefaultValue();
        this.exampleValue = property.getExampleValue();
        this.mik = property.getMik();
        this.propertyDescriptorOrigin = property.getPropertyDescriptorOrigin() != null ? property.getPropertyDescriptorOrigin().name() : null;
        this.descriptorId = property.getDescriptorId();
        this.cardinality = property.getCardinalityProperty();
        this.definedInContext = contextId != null && property.isDefinedInContext(contextId);
        this.originOfValue = property.getOriginOfValue(contextId, ""); // TODO relationIdentifier needed in RelatedResources
        this.overwriteInfos = propertyDiffs == null ? null : propertyDiffs.stream()
                .map(diff -> new PropertyOverwriteInfoDTO(diff, property.isEncrypted()))
                .collect(Collectors.toList());
    }
}
