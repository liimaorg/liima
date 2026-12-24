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
import ch.mobi.itc.mobiliar.rest.dtos.TemplateMapper;
import ch.puzzle.itc.mobiliar.business.domain.commons.CommonDomainService;
import ch.puzzle.itc.mobiliar.business.environment.entity.AbstractContext;
import ch.puzzle.itc.mobiliar.business.resourcegroup.entity.ResourceContextEntity;
import ch.puzzle.itc.mobiliar.business.resourcegroup.entity.ResourceEntity;
import ch.puzzle.itc.mobiliar.business.resourcegroup.entity.ResourceGroupEntity;
import ch.puzzle.itc.mobiliar.business.resourcegroup.entity.ResourceTypeContextEntity;
import ch.puzzle.itc.mobiliar.business.resourcegroup.entity.ResourceTypeEntity;
import ch.puzzle.itc.mobiliar.business.resourcerelation.entity.ResourceRelationContextEntity;
import ch.puzzle.itc.mobiliar.business.resourcerelation.entity.ResourceRelationTypeContextEntity;
import ch.puzzle.itc.mobiliar.business.template.boundary.TemplateEditor;
import ch.puzzle.itc.mobiliar.business.template.control.TemplatesScreenDomainService;
import ch.puzzle.itc.mobiliar.business.template.entity.RevisionInformation;
import ch.puzzle.itc.mobiliar.business.template.entity.TemplateDescriptorEntity;
import ch.puzzle.itc.mobiliar.business.resourcegroup.boundary.ResourceLocator;
import ch.puzzle.itc.mobiliar.business.security.boundary.PermissionBoundary;
import ch.puzzle.itc.mobiliar.business.security.entity.Action;
import ch.puzzle.itc.mobiliar.business.security.entity.Permission;
import ch.puzzle.itc.mobiliar.common.exception.AMWException;
import ch.puzzle.itc.mobiliar.common.exception.NotFoundException;
import ch.puzzle.itc.mobiliar.common.exception.TemplateNotDeletableException;
import ch.puzzle.itc.mobiliar.common.exception.NotAuthorizedException;
import ch.puzzle.itc.mobiliar.common.exception.ValidationException;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;

import javax.enterprise.context.RequestScoped;
import javax.inject.Inject;
import javax.persistence.EntityManager;
import javax.persistence.OptimisticLockException;
import javax.ws.rs.*;
import javax.ws.rs.core.Response;
import java.net.URI;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import static javax.ws.rs.core.MediaType.APPLICATION_JSON;

/**
 * Rest boundary for Resource and Resource Type Templates
 */
@RequestScoped
@Path("/resources/templates")
@Tag(name = "/resources/templates")
@Consumes(APPLICATION_JSON)
@Produces(APPLICATION_JSON)
public class ResourceTemplatesRest {

    @Inject
    TemplateMapper templateMapper;

    @Inject
    TemplatesScreenDomainService templateService;

    @Inject
    TemplateEditor templateEditor;

    @Inject
    private EntityManager entityManager;

    @Inject
    PermissionBoundary permissionBoundary;

    @Inject
    ResourceLocator resourceLocator;

    @Inject
    private CommonDomainService commonService;

    @GET
    @Path("/{resourceGroupName}/{releaseName}")
    @Operation(summary = "Get all templates for a resource in a specific release")
    public List<TemplateDTO> getResourceTemplates(@PathParam("resourceGroupName") String resourceGroupName,
                                                  @PathParam("releaseName") String releaseName) throws ValidationException {
        assertCanReadTemplates(resourceGroupName, releaseName);
        List<TemplateDTO> templateDTOs = new ArrayList<>();
        List<TemplateDescriptorEntity> templates = templateService.getGlobalTemplateDescriptorsForResource(resourceGroupName, releaseName);

        for (TemplateDescriptorEntity template : templates) {
            TemplateDTO temp = new TemplateDTO(template);
            templateDTOs.add(temp);
        }
        return templateDTOs;
    }

    @GET
    @Path("/{resourceId: \\d+}")
    @Operation(summary = "Get all templates for a resource, including inherited resource type templates")
    public List<TemplateDTO> getResourceTemplatesById(@PathParam("resourceId") Integer resourceId) throws NotFoundException {
        ResourceEntity resource = entityManager.find(ResourceEntity.class, resourceId);
        if (resource == null) {
            throw new NotFoundException("Resource not found");
        }
        List<TemplateDescriptorEntity> resourceTemplates = new ArrayList<>();
        if (permissionBoundary.hasPermission(Permission.RESOURCE_TEMPLATE, null, Action.READ, resource, null)) {
            resourceTemplates = templateService.getGlobalTemplateDescriptorsForResource(resource);
        }
        resourceTemplates.forEach(template -> template.setSourceType(TemplateDescriptorEntity.TemplateSourceType.RESOURCE));
        List<TemplateDescriptorEntity> resourceTypeTemplates = new ArrayList<>();
        if (permissionBoundary.hasPermission(Permission.RESOURCETYPE_TEMPLATE, null, Action.READ, null, resource.getResourceType())) {
            resourceTypeTemplates = templateService.getGlobalTemplateDescriptorsForResourceType(resource.getResourceType());
        }
        resourceTypeTemplates.forEach(template -> template.setSourceType(TemplateDescriptorEntity.TemplateSourceType.RESOURCE_TYPE));
        List<TemplateDescriptorEntity> combinedTemplates = Stream.concat(resourceTemplates.stream(), resourceTypeTemplates.stream())
                .collect(Collectors.toList());
        return combinedTemplates.stream()
                .map(TemplateDTO::new)
                .collect(Collectors.toList());
    }

    @GET
    @Path("/resourceType/{resourceTypeId: \\d+}")
    @Operation(summary = "Get all templates for a resource type")
    public Response getResourceTypeTemplatesById(@PathParam("resourceTypeId") Integer resourceTypeId) throws NotFoundException {

        ResourceTypeEntity resourceType = entityManager.find(ResourceTypeEntity.class, resourceTypeId);
        if (resourceType == null) {
            throw new NotFoundException("Resource type not found");
        }
        if (!permissionBoundary.hasPermission(Permission.RESOURCETYPE_TEMPLATE, null, Action.READ, null, resourceType)) {
            throw new NotAuthorizedException("Not authorized to read the templates of this resource type");
        }
        List<TemplateDescriptorEntity> templates = templateService.getGlobalTemplateDescriptorsForResourceType(resourceType);
        List<TemplateDTO> templateDTOs = new ArrayList<>();
        for (TemplateDescriptorEntity template : templates) {
            templateDTOs.add(new TemplateDTO(template));
        }
        return Response.status(Response.Status.OK).entity(templateDTOs).build();
    }

    @POST
    @Path("/addForResource/{id : \\d+}")
    @Operation(summary = "Add new resource template")
    public Response addNewResourceTemplate(@Parameter(description = "Resource ID") @PathParam("id") Integer id, TemplateDTO request)
            throws AMWException {
        TemplateDescriptorEntity template = templateMapper.toTemplateDescriptorEntity(request, null);
        templateEditor.saveTemplateForResource(template, id);
        return Response.status(Response.Status.OK).build();
    }

    @PUT
    @Path("updateForResource/{id : \\d+}")
    @Operation(summary = "Modify existing template for resource")
    public Response modifyResourceTemplate(@Parameter(description = "Resource ID") @PathParam("id") Integer id, TemplateDTO request) throws AMWException, OptimisticLockException {
        TemplateDescriptorEntity template = templateMapper.toTemplateDescriptorEntity(request, null);
        templateEditor.saveTemplateForResource(template, id);
        return Response.created(URI.create("resources/template/updateForResource" + template.getId())).build();
    }

    @POST
    @Path("/addForResourceType/{id : \\d+}")
    @Operation(summary = "Add new resourceType template")
    public Response addNewResourceTypeTemplate(@Parameter(description = "Resource ID") @PathParam("id") Integer id, TemplateDTO request)
            throws AMWException {
        TemplateDescriptorEntity template = templateMapper.toTemplateDescriptorEntity(request, null);
        templateEditor.saveTemplateForResourceType(template, id);
        return Response.status(Response.Status.OK).build();
    }

    @PUT
    @Path("updateForResourceType/{id : \\d+}")
    @Operation(summary = "Modify existing template for resourceType")
    public Response modifyResourceTypeTemplate(@Parameter(description = "Resource ID") @PathParam("id") Integer id, TemplateDTO request) throws AMWException, OptimisticLockException {
        TemplateDescriptorEntity template = templateMapper.toTemplateDescriptorEntity(request, null);
        templateEditor.saveTemplateForResourceType(template, id);
        return Response.created(URI.create("resources/template/updateForResource" + template.getId())).build();
    }

    @GET
    @Path("/targetPlatforms")
    @Operation(summary = "Get all targetPlatforms ")
    public Response getTargetPlatformsForContextId() {
        List<String> targetPlatformNames = commonService.getRuntimeResourceGroups().stream()
                .map(ResourceGroupEntity::getName)
                .collect(Collectors.toUnmodifiableList());
        return Response.ok(targetPlatformNames).build();
    }

    @GET
    @Path("/{id}/revisions")
    @Operation(summary = "Get all revisions of a specific resource template")
    public Response getTemplateRevisions(@PathParam("id") int id) throws NotFoundException {
        assertCanReadTemplateRevisions(id);
        List<RevisionInformation> revisions = templateEditor.getTemplateRevisions(id);
        if (revisions.isEmpty()) {
            throw new NotFoundException("No template revisions found");
        }
        return Response.ok(revisions).build();
    }

    @GET
    @Path("/{id}/revisions/{revisionId}")
    @Operation(summary = "Get a specific revision of a resource template")
    public Response getTemplateByIdAndRevision(@PathParam("id") int id, @PathParam("revisionId") int revisionId)
            throws NotFoundException {
        assertCanReadTemplateRevisions(id);
        TemplateDescriptorEntity template = templateEditor.getTemplateByIdAndRevision(id, revisionId);
        if (template == null) {
            throw new NotFoundException("No template with id " + id + " and revision id " + revisionId + " found");
        }
        return Response.ok(new TemplateDTO(template)).build();
    }

    @GET
    @Path("/{resourceGroupName}/{releaseName}/{templateName}")
    @Operation(summary = "Get a template for a resource in a specific release")
    public TemplateDTO getResourceTemplate(@PathParam("resourceGroupName") String resourceGroupName,
                                           @PathParam("releaseName") String releaseName,
                                           @PathParam("templateName") String templateName) throws ValidationException, NotFoundException {
        assertCanReadTemplates(resourceGroupName, releaseName);
        TemplateDescriptorEntity template = getTemplate(resourceGroupName, releaseName, templateName);
        if (template == null) {
            throw new NotFoundException("Template not found");
        }
        return new TemplateDTO(template);
    }

    @DELETE
    @Path("/{resourceGroupName}/{releaseName}/{templateName}")
    @Operation(summary = "Delete a template for a resource in a specific release")
    public Response deleteResourceTemplate(@PathParam("resourceGroupName") String resourceGroupName,
                                           @PathParam("releaseName") String releaseName,
                                           @PathParam("templateName") String templateName) throws AMWException {
        try {
            templateEditor.removeTemplate(resourceGroupName, releaseName, templateName);
        } catch (TemplateNotDeletableException e) {
            return Response.status(Response.Status.BAD_REQUEST).build();
        }
        return Response.status(Response.Status.OK).build();
    }

    @DELETE
    @Path("/{id : \\d+}")
    @Operation(summary = "Remove a template")
    public Response deleteTemplate(@PathParam("id") Integer id) throws TemplateNotDeletableException {
        templateEditor.removeTemplate(id);
        return Response.status(Response.Status.NO_CONTENT).build();
    }

    @POST
    @Path("/{resourceGroupName}/{releaseName}")
    @Operation(summary = "Create a template for a resource in a specific release")
    public Response createResourceTemplates(@PathParam("resourceGroupName") String resourceGroupName,
                                            @PathParam("releaseName") String releaseName,
                                            TemplateDTO templateDTO) throws AMWException {
        // make sure id isn't set or save will try to update the template
        templateDTO.setId(null);
        TemplateDescriptorEntity template = templateMapper.toTemplateDescriptorEntity(templateDTO, null);

        templateEditor.saveTemplateForResource(template, resourceGroupName, releaseName);
        return Response.ok(new TemplateDTO(template)).build();
    }

    @PUT
    @Path("/{resourceGroupName}/{releaseName}/{templateName}")
    @Operation(summary = "Update a template for a resource in a specific release")
    public Response updateResourceTemplates(@PathParam("resourceGroupName") String resourceGroupName,
                                            @PathParam("releaseName") String releaseName,
                                            @PathParam("templateName") String templateName,
                                            TemplateDTO templateDTO) throws AMWException {
        TemplateDescriptorEntity template = getTemplate(resourceGroupName, releaseName, templateName);
        if (template == null) {
            throw new NotFoundException("Template not found");
        }
        template = templateMapper.toTemplateDescriptorEntity(templateDTO, template);

        templateEditor.saveTemplateForResource(template, resourceGroupName, releaseName);
        return Response.ok(new TemplateDTO(template)).build();
    }

    private void assertCanReadTemplateRevisions(int id) throws NotFoundException {
        TemplateDescriptorEntity template = templateEditor.getTemplateById(id);
        if (template == null) {
            throw new NotFoundException("Template not found");
        }
        AbstractContext owner = templateService.getOwnerOfTemplate(template);
        boolean canRead = false;
        if (owner instanceof ResourceContextEntity) {
            canRead = permissionBoundary.hasPermission(Permission.RESOURCE_TEMPLATE, null, Action.READ,
                    ((ResourceContextEntity) owner).getContextualizedObject(), null);
        } else if (owner instanceof ResourceRelationContextEntity) {
            canRead = permissionBoundary.hasPermission(Permission.RESOURCE_TEMPLATE, null, Action.READ,
                    ((ResourceRelationContextEntity) owner).getContextualizedObject().getMasterResource(), null);
        } else if (owner instanceof ResourceTypeContextEntity) {
            canRead = permissionBoundary.hasPermission(Permission.RESOURCETYPE_TEMPLATE, null, Action.READ,
                    null, ((ResourceTypeContextEntity) owner).getContextualizedObject());
        } else if (owner instanceof ResourceRelationTypeContextEntity) {
            canRead = permissionBoundary.hasPermission(Permission.RESOURCETYPE_TEMPLATE, null, Action.READ,
                    null, ((ResourceRelationTypeContextEntity) owner).getContextualizedObject().getResourceTypeA());
        }
        if (!canRead) {
            throw new NotAuthorizedException("Not authorized to read the revisions of this template");
        }
    }

    private void assertCanReadTemplates(String resourceGroupName, String releaseName) throws ValidationException {
        ResourceEntity resource = resourceLocator.getResourceByGroupNameAndRelease(resourceGroupName, releaseName);
        if (resource != null && !permissionBoundary.hasPermission(Permission.RESOURCE_TEMPLATE, null, Action.READ, resource, null)) {
            throw new NotAuthorizedException("Not authorized to read the templates of this resource");
        }
    }

    private TemplateDescriptorEntity getTemplate(String resourceGroupName, String releaseName, String templateName) throws ValidationException {
        List<TemplateDescriptorEntity> templates = templateService.getGlobalTemplateDescriptorsForResource(resourceGroupName, releaseName);
        for (TemplateDescriptorEntity template : templates) {
            if (templateName.equals(template.getName())) {
                return template;
            }
        }
        return null;
    }

}
