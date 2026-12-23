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

package ch.mobi.itc.mobiliar.rest.resources;

import ch.mobi.itc.mobiliar.rest.dtos.TemplateDTO;
import ch.puzzle.itc.mobiliar.business.resourcerelation.boundary.ResourceRelationLocator;
import ch.puzzle.itc.mobiliar.business.resourcerelation.entity.ConsumedResourceRelationEntity;
import ch.puzzle.itc.mobiliar.business.template.control.TemplatesScreenDomainService;
import ch.puzzle.itc.mobiliar.business.template.entity.TemplateDescriptorEntity;
import ch.puzzle.itc.mobiliar.business.security.boundary.PermissionBoundary;
import ch.puzzle.itc.mobiliar.business.security.entity.Action;
import ch.puzzle.itc.mobiliar.business.security.entity.Permission;
import ch.puzzle.itc.mobiliar.common.exception.NotFoundException;
import ch.puzzle.itc.mobiliar.common.exception.ResourceNotFoundException;
import ch.puzzle.itc.mobiliar.common.exception.NotAuthorizedException;
import ch.puzzle.itc.mobiliar.common.exception.ValidationException;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;

import javax.enterprise.context.RequestScoped;
import javax.inject.Inject;
import javax.ws.rs.GET;
import javax.ws.rs.Path;
import javax.ws.rs.PathParam;
import javax.ws.rs.Produces;
import javax.ws.rs.core.MediaType;
import java.util.ArrayList;
import java.util.List;

/**
 * Rest boundary for Resource-Relation-Templates
 */
@RequestScoped
@Path("/resources/{resourceGroupName}/{releaseName}/relations/{relatedResourceGroupName}/{relatedReleaseName}/templates")
@Tag(name = "/resources/{resourceGroupName}/{releaseName}/relations/{relatedResourceGroupName}/{relatedReleaseName}/templates", description = "Resource relation templates")
public class ResourceRelationTemplatesRest {

    @Inject
    ResourceRelationLocator resourceRelationLocator;

    @Inject
    TemplatesScreenDomainService templateService;

    @Inject
    PermissionBoundary permissionBoundary;

    @GET
    @Produces(MediaType.APPLICATION_JSON)
    @Operation(summary = "Get one or all templates for a resource in a specific release")
    public List<TemplateDTO> getResourceRelationTemplates(@PathParam("resourceGroupName") String resourceGroupName,
            @PathParam("releaseName") String releaseName,
            @PathParam("relatedResourceGroupName") String relatedResourceGroupName,
            @PathParam("relatedReleaseName") String relatedReleaseName) throws ValidationException, ResourceNotFoundException {

        List<TemplateDescriptorEntity> templates = getRelTemplates(resourceGroupName, releaseName,
                relatedResourceGroupName, relatedReleaseName);
        List<TemplateDTO> templateDTOs = new ArrayList<>();
        for (TemplateDescriptorEntity template : templates) {
            TemplateDTO temp = new TemplateDTO(template);
            templateDTOs.add(temp);
        }
        return templateDTOs;
    }

    @GET
    @Path("/{templateName}")
    @Produces(MediaType.APPLICATION_JSON)
    @Operation(summary = "Get one or all templates for a resource in a specific release")
    public TemplateDTO getResourceRelationTemplate(@PathParam("resourceGroupName") String resourceGroupName,
            @PathParam("releaseName") String releaseName,
            @PathParam("relatedResourceGroupName") String relatedResourceGroupName,
            @PathParam("relatedReleaseName") String relatedReleaseName, @PathParam("templateName") String templateName)
            throws ValidationException, NotFoundException {

        List<TemplateDescriptorEntity> templates = getRelTemplates(resourceGroupName, releaseName,
                relatedResourceGroupName, relatedReleaseName);

        for (TemplateDescriptorEntity template : templates) {
            if (templateName.equals(template.getName())) {
                return new TemplateDTO(template);
            }
        }

        throw new NotFoundException("Template not found");
    }

    private List<TemplateDescriptorEntity> getRelTemplates(String resourceGroupName, String releaseName,
            String relatedResourceGroupName, String relatedReleaseName) throws ValidationException, ResourceNotFoundException {
        List<ConsumedResourceRelationEntity> resRelList = resourceRelationLocator
                .getResourceRelationList(resourceGroupName, releaseName, relatedResourceGroupName, relatedReleaseName);

        List<TemplateDescriptorEntity> templates = new ArrayList<>();
        for (ConsumedResourceRelationEntity resRel : resRelList) {
            if (!permissionBoundary.hasPermission(Permission.RESOURCE_TEMPLATE, null, Action.READ,
                    resRel.getMasterResource(), null)) {
                throw new NotAuthorizedException("Not authorized to read the templates of this resource relation");
            }
            List<TemplateDescriptorEntity> temp = templateService.getTemplatesForResourceRelation(resRel);
            for (TemplateDescriptorEntity t : temp) {
                t.setRelatedResourceIdentifier(resRel.getIdentifier());
            }
            templates.addAll(temp);
        }
        return templates;
    }
}
