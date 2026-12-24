/*
 * AMW - Automated Middleware allows you to manage the configurations of
 * your Java EE applications on an unlimited number of different environments
 * with various versions, including the automated deployment of those apps.
 * Copyright (C) 2013-2026 by Puzzle ITC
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

package ch.puzzle.itc.mobiliar.business.template.boundary;


import ch.puzzle.itc.mobiliar.business.property.entity.ResourceEditRelation;
import ch.puzzle.itc.mobiliar.business.resourcegroup.boundary.ResourceTypeLocator;
import ch.puzzle.itc.mobiliar.business.resourcegroup.entity.ResourceTypeEntity;
import ch.puzzle.itc.mobiliar.business.resourcerelation.boundary.ResourceRelationMapper;
import ch.puzzle.itc.mobiliar.business.resourcerelation.control.ResourceRelationService;
import ch.puzzle.itc.mobiliar.business.resourcerelation.entity.AbstractResourceRelationEntity;
import ch.puzzle.itc.mobiliar.business.resourcerelation.entity.ResourceRelationTypeEntity;
import ch.puzzle.itc.mobiliar.business.security.boundary.PermissionBoundary;
import ch.puzzle.itc.mobiliar.business.security.entity.Action;
import ch.puzzle.itc.mobiliar.business.security.entity.Permission;
import ch.puzzle.itc.mobiliar.business.template.control.TemplatesScreenDomainService;
import ch.puzzle.itc.mobiliar.business.template.entity.TemplateDescriptorEntity;
import ch.puzzle.itc.mobiliar.common.exception.NotFoundException;
import ch.puzzle.itc.mobiliar.common.exception.ResourceNotFoundException;

import javax.ejb.Stateless;
import javax.inject.Inject;
import javax.persistence.EntityManager;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;
import java.util.stream.Stream;

@Stateless
public class GetRelationTemplatesService implements GetRelationTemplatesUseCase {

    @Inject
    ResourceRelationMapper resourceRelationMapper;

    @Inject
    ResourceRelationService resourceRelationService;

    @Inject
    TemplatesScreenDomainService templateService;

    @Inject
    ResourceTypeLocator resourceTypeLocator;

    @Inject
    EntityManager entityManager;

    @Inject
    PermissionBoundary permissionBoundary;

    @Override
    public List<TemplateDescriptorEntity> getTemplatesForResourceRelation(Integer relationId)
            throws ResourceNotFoundException {
        ResourceEditRelation resourceEditRelation = resourceRelationMapper.toResourceEditRelation(relationId);
        List<TemplateDescriptorEntity> relationTemplates = canReadRelationTemplates(resourceEditRelation)
                ? templateService.getGlobalTemplatesForResourceRelation(resourceEditRelation)
                : new ArrayList<>();
        relationTemplates.forEach(template -> template.setSourceType(TemplateDescriptorEntity.TemplateSourceType.RESOURCE_RELATION));
        List<TemplateDescriptorEntity> relationTypeTemplates = canReadRelationTypeTemplates(resourceEditRelation.getResRelTypeId())
                ? templateService.getGlobalTemplatesForResourceRelationType(resourceEditRelation)
                : new ArrayList<>();
        relationTypeTemplates.forEach(template -> template.setSourceType(TemplateDescriptorEntity.TemplateSourceType.RESOURCE_TYPE_RELATION));

        return Stream.concat(relationTemplates.stream(), relationTypeTemplates.stream())
                .collect(Collectors.toList());
    }

    @Override
    public List<TemplateDescriptorEntity> getTemplatesForResourceTypeRelation(Integer resourceTypeId, Integer relTypeId)
            throws NotFoundException {
        ResourceTypeEntity resourceType = resourceTypeLocator.getResourceType(resourceTypeId);
        if (resourceType == null) {
            throw new NotFoundException("ResourceType with id " + resourceTypeId + " not found");
        }
        ResourceRelationTypeEntity relationType = entityManager.find(ResourceRelationTypeEntity.class, relTypeId);
        if (relationType == null) {
            throw new NotFoundException("ResourceRelationType with id " + relTypeId + " not found");
        }
        if (!canReadRelationTypeTemplates(relTypeId)) {
            throw new ch.puzzle.itc.mobiliar.common.exception.NotAuthorizedException("Not authorized to read the templates of resource type relations");
        }
        ResourceEditRelation relation = new ResourceEditRelation(
                null, null, null, null, null, null, null, null,
                null, null, relTypeId, null,
                ResourceEditRelation.Mode.TYPE.name(), null);

        List<TemplateDescriptorEntity> relationTemplates = templateService.getGlobalTemplatesForResourceRelationType(relation);
        relationTemplates.forEach(template -> template.setSourceType(TemplateDescriptorEntity.TemplateSourceType.RESOURCE_TYPE_RELATION));

        return relationTemplates;
    }

    private boolean canReadRelationTemplates(ResourceEditRelation relation) {
        AbstractResourceRelationEntity entity = resourceRelationService.getResourceRelation(relation.getResRelId());
        return entity != null && permissionBoundary.hasPermission(Permission.RESOURCE_TEMPLATE, null, Action.READ,
                entity.getMasterResource(), null);
    }

    private boolean canReadRelationTypeTemplates(Integer relTypeId) {
        ResourceRelationTypeEntity relationType = entityManager.find(ResourceRelationTypeEntity.class, relTypeId);
        return relationType != null && permissionBoundary.hasPermission(Permission.RESOURCETYPE_TEMPLATE, null,
                Action.READ, null, relationType.getResourceTypeA());
    }
}
