package ch.puzzle.itc.mobiliar.business.server.boundary;

import ch.puzzle.itc.mobiliar.business.environment.entity.ContextDependency;
import ch.puzzle.itc.mobiliar.business.environment.entity.ContextEntity;
import ch.puzzle.itc.mobiliar.business.property.entity.PropertyDescriptorEntity;
import ch.puzzle.itc.mobiliar.business.property.entity.PropertyEntity;
import ch.puzzle.itc.mobiliar.business.resourcegroup.entity.ResourceEntity;
import ch.puzzle.itc.mobiliar.business.resourcegroup.entity.ResourceFactory;
import ch.puzzle.itc.mobiliar.business.resourcegroup.entity.ResourceTypeEntity;
import ch.puzzle.itc.mobiliar.business.resourcerelation.entity.ConsumedResourceRelationEntity;
import ch.puzzle.itc.mobiliar.business.resourcerelation.entity.ResourceRelationTypeEntity;
import ch.puzzle.itc.mobiliar.business.server.entity.ServerTuple;
import ch.puzzle.itc.mobiliar.test.testrunner.PersistenceTestExtension;
import org.hibernate.SessionFactory;
import org.hibernate.stat.Statistics;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.InjectMocks;
import org.mockito.junit.jupiter.MockitoExtension;

import javax.persistence.EntityManager;
import javax.persistence.PersistenceContext;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

@ExtendWith({MockitoExtension.class, PersistenceTestExtension.class})
class ServerViewPersistenceTest {

    @PersistenceContext
    EntityManager entityManager;

    @InjectMocks
    ServerView serverView;

    private ContextEntity environment;
    private ResourceEntity appServer;
    private ResourceEntity node;
    private ResourceTypeEntity nodeType;
    private ConsumedResourceRelationEntity relation;

    @BeforeEach
    void setUp() {
        environment = new ContextEntity();
        environment.setName("test-env");
        entityManager.persist(environment);
        ResourceTypeEntity appServerType = new ResourceTypeEntity();
        appServerType.setName("APPLICATIONSERVER");
        entityManager.persist(appServerType);
        nodeType = new ResourceTypeEntity();
        nodeType.setName("NODE");
        entityManager.persist(nodeType);
        appServer = ResourceFactory.createNewResource("appserver");
        appServer.setResourceType(appServerType);
        entityManager.persist(appServer);
        node = ResourceFactory.createNewResource("node");
        node.setResourceType(nodeType);
        entityManager.persist(node);
        relation = relate(appServer, node);
        ResourceTypeEntity runtimeType = new ResourceTypeEntity();
        runtimeType.setName("RUNTIME");
        entityManager.persist(runtimeType);
        ResourceEntity runtime = ResourceFactory.createNewResource("runtime");
        runtime.setResourceType(runtimeType);
        entityManager.persist(runtime);
        relate(appServer, runtime);
    }

    @ParameterizedTest
    @ValueSource(booleans = {true, false})
    void includesNodeRelationIdWithoutAdditionalQueries(boolean definedOnNode) {
        addHostName(definedOnNode ? node.getOrCreateContext(environment) : relation.getOrCreateContext(environment));
        entityManager.flush();
        entityManager.clear();
        Statistics statistics = entityManager.getEntityManagerFactory().unwrap(SessionFactory.class).getStatistics();
        boolean statisticsEnabled = statistics.isStatisticsEnabled();
        statistics.setStatisticsEnabled(true);
        statistics.clear();
        try {
            List<ServerTuple> servers = definedOnNode
                    ? serverView.getNodeServers(null, null, null, null, null)
                    : serverView.getAppServers(null, null, null, null, null);

            assertEquals(1, servers.size());
            ServerTuple server = servers.get(0);
            assertEquals(appServer.getId(), server.getAppServerId());
            assertEquals(appServer.getResourceGroup().getId(), server.getAppServerResourceGroupId());
            assertEquals(node.getId(), server.getNodeId());
            assertEquals(relation.getId(), server.getNodeRelationId());
            assertEquals(environment.getId(), server.getEnvironmentId());
            assertEquals(definedOnNode, server.isDefinedOnNode());
            assertEquals(1, statistics.getPrepareStatementCount());
        } finally {
            statistics.setStatisticsEnabled(statisticsEnabled);
        }
    }

    @Test
    void retainsNodesWithoutAnAppServerOrRelation() {
        ResourceEntity standalone = ResourceFactory.createNewResource("standalone");
        standalone.setResourceType(nodeType);
        entityManager.persist(standalone);
        addHostName(standalone.getOrCreateContext(environment));
        entityManager.flush();
        entityManager.clear();

        List<ServerTuple> servers = serverView.getNodeServers(null, null, null, null, null);

        assertEquals(1, servers.size());
        assertEquals(standalone.getId(), servers.get(0).getNodeId());
        assertNull(servers.get(0).getAppServerId());
        assertNull(servers.get(0).getNodeRelationId());
    }

    private ConsumedResourceRelationEntity relate(ResourceEntity master, ResourceEntity slave) {
        ResourceRelationTypeEntity relationType = new ResourceRelationTypeEntity();
        relationType.setResourceTypes(master.getResourceType(), slave.getResourceType());
        entityManager.persist(relationType);
        ConsumedResourceRelationEntity resourceRelation = new ConsumedResourceRelationEntity();
        resourceRelation.setMasterResource(master);
        resourceRelation.setSlaveResource(slave);
        resourceRelation.setResourceRelationType(relationType);
        entityManager.persist(resourceRelation);
        return resourceRelation;
    }

    private void addHostName(ContextDependency<?> definition) {
        PropertyDescriptorEntity descriptor = new PropertyDescriptorEntity();
        descriptor.setPropertyName("hostName");
        entityManager.persist(descriptor);
        PropertyEntity property = new PropertyEntity();
        property.setDescriptor(descriptor);
        property.setValue("host.example");
        definition.addProperty(property);
        entityManager.persist(definition);
    }
}
