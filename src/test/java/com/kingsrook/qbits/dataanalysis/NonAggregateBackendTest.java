/*
 * QQQ - Low-code Application Framework for Engineers.
 * Copyright (C) 2021-2025.  Kingsrook, LLC
 * 651 N Broad St Ste 205 # 6917 | Middletown DE 19709 | United States
 * contact@kingsrook.com
 * https://github.com/Kingsrook/
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     https://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package com.kingsrook.qbits.dataanalysis;

import java.time.ZoneId;
import java.util.List;
import java.util.Map;
import com.fasterxml.jackson.databind.JsonNode;
import com.kingsrook.qbits.dataanalysis.api.DataAnalysisApi;
import com.kingsrook.qbits.dataanalysis.engine.AnalysisBackend;
import com.kingsrook.qbits.dataanalysis.engine.CoreAnalysisBackend;
import com.kingsrook.qbits.dataanalysis.model.DataAnalysisTables;
import com.kingsrook.qbits.dataanalysis.permissions.DataAnalysisPermissions;
import com.kingsrook.qbits.dataanalysis.processes.TableConfigDefaultsProcess;
import com.kingsrook.qbits.dataanalysis.result.ColumnProfileRequest;
import com.kingsrook.qbits.dataanalysis.result.CompareRequest;
import com.kingsrook.qbits.dataanalysis.result.CorrelationRequest;
import com.kingsrook.qbits.dataanalysis.result.CrosstabRequest;
import com.kingsrook.qbits.dataanalysis.result.DistinctValuesRequest;
import com.kingsrook.qbits.dataanalysis.result.DuplicatesRequest;
import com.kingsrook.qbits.dataanalysis.result.PivotMeasure;
import com.kingsrook.qbits.dataanalysis.result.PivotRequest;
import com.kingsrook.qbits.dataanalysis.result.ScatterRequest;
import com.kingsrook.qbits.dataanalysis.result.ShiftRequest;
import com.kingsrook.qbits.dataanalysis.result.TableProfileRequest;
import com.kingsrook.qqq.backend.core.actions.interfaces.AggregateInterface;
import com.kingsrook.qqq.backend.core.actions.interfaces.CountInterface;
import com.kingsrook.qqq.backend.core.actions.interfaces.QueryInterface;
import com.kingsrook.qqq.backend.core.actions.permissions.PermissionsHelper;
import com.kingsrook.qqq.backend.core.context.QContext;
import com.kingsrook.qqq.backend.core.exceptions.QPermissionDeniedException;
import com.kingsrook.qqq.backend.core.instances.AbstractQQQApplication;
import com.kingsrook.qqq.backend.core.instances.QInstanceEnricher;
import com.kingsrook.qqq.backend.core.model.metadata.QAuthenticationType;
import com.kingsrook.qqq.backend.core.model.metadata.QBackendMetaData;
import com.kingsrook.qqq.backend.core.model.metadata.QInstance;
import com.kingsrook.qqq.backend.core.model.metadata.authentication.QAuthenticationMetaData;
import com.kingsrook.qqq.backend.core.model.metadata.code.QCodeReference;
import com.kingsrook.qqq.backend.core.model.metadata.fields.QFieldMetaData;
import com.kingsrook.qqq.backend.core.model.metadata.fields.QFieldType;
import com.kingsrook.qqq.backend.core.model.metadata.tables.QTableMetaData;
import com.kingsrook.qqq.backend.core.model.session.QSession;
import com.kingsrook.qqq.backend.core.modules.authentication.QAuthenticationModuleCustomizerInterface;
import com.kingsrook.qqq.backend.core.modules.backend.QBackendModuleDispatcher;
import com.kingsrook.qqq.backend.core.modules.backend.QBackendModuleInterface;
import com.kingsrook.qqq.backend.core.modules.backend.implementations.memory.MemoryBackendModule;
import com.kingsrook.qqq.middleware.javalin.QApplicationJavalinServer;
import com.kingsrook.qqq.middleware.javalin.QJavalinImplementation;
import com.kingsrook.qqq.middleware.javalin.specs.invoke.UiApiInvoker;
import com.kingsrook.qqq.middleware.javalin.specs.invoke.UiApiRequest;
import com.kingsrook.qqq.openapi.model.HttpMethod;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/*******************************************************************************
 ** Non-aggregate backends (such as APIBackendModule) degrade cleanly to
 ** non-analyzable instead of throwing IllegalStateException / HTTP 500.
 *******************************************************************************/
class NonAggregateBackendTest extends EngineFixture
{
   private static final String API_BACKEND = "api";
   private static final String API_TABLE = "api_users";
   private static final String NULL_AGGREGATE_BACKEND = "null_agg";
   private static final String NULL_AGGREGATE_TABLE = "null_agg_items";
   private static final String QUERY_ONLY_BACKEND = "query_only";
   private static final String QUERY_ONLY_TABLE = "query_only_orders";

   private QApplicationJavalinServer server;
   private UiApiInvoker invoker;

   /*******************************************************************************
    ** Backend module that inherits QBackendModuleInterface's default
    ** getAggregateInterface(), throwing IllegalStateException like APIBackendModule.
    *******************************************************************************/
   public static class StubApiBackendModule implements QBackendModuleInterface
   {
      /*******************************************************************************
       ** Unique backend type registered with QBackendModuleDispatcher.
       *******************************************************************************/
      @Override
      public String getBackendType()
      {
         return ("stub-api");
      }
   }

   /*******************************************************************************
    ** Backend module whose getAggregateInterface() explicitly returns null.
    *******************************************************************************/
   public static class NullAggregateBackendModule implements QBackendModuleInterface
   {
      /*******************************************************************************
       ** Unique backend type registered with QBackendModuleDispatcher.
       *******************************************************************************/
      @Override
      public String getBackendType()
      {
         return ("stub-null-aggregate");
      }

      /*******************************************************************************
       ** Return null rather than throwing IllegalStateException.
       *******************************************************************************/
      @Override
      public AggregateInterface getAggregateInterface()
      {
         return (null);
      }
   }

   /*******************************************************************************
    ** Query/count-capable backend that does not implement getAggregateInterface().
    *******************************************************************************/
   public static class QueryOnlyBackendModule implements QBackendModuleInterface
   {
      private final MemoryBackendModule delegate = new MemoryBackendModule();

      /*******************************************************************************
       ** Unique backend type registered with QBackendModuleDispatcher.
       *******************************************************************************/
      @Override
      public String getBackendType()
      {
         return ("stub-query-only");
      }

      /*******************************************************************************
       ** Delegate query execution to memory while leaving aggregate unimplemented.
       *******************************************************************************/
      @Override
      public QueryInterface getQueryInterface()
      {
         return (delegate.getQueryInterface());
      }

      /*******************************************************************************
       ** Delegate count execution to memory while leaving aggregate unimplemented.
       *******************************************************************************/
      @Override
      public CountInterface getCountInterface()
      {
         return (delegate.getCountInterface());
      }
   }

   /*******************************************************************************
    ** Grant read and analyze permissions on both memory and API tables to prove
    ** non-aggregate backends stay non-analyzable even for fully authorized users.
    *******************************************************************************/
   public static class Sessions implements QAuthenticationModuleCustomizerInterface
   {
      /*******************************************************************************
       ** Populate session grants including explicit analyze on the API table.
       *******************************************************************************/
      @Override
      public void customizeSession(QInstance instance, QSession session, Map<String, Object> context)
      {
         QSession grants = TestSupport.admin()
            .withPermissions("orders.read", "orders.analyze", "customer.read", "customer.analyze", API_TABLE + ".read", API_TABLE + ".analyze")
            .withSecurityKeyValue("orders.all", true);
         session.setPermissions(grants.getPermissions());
         session.setSecurityKeyValues(grants.getSecurityKeyValues());
         session.withSecurityKeyValue("data_analysis_user", session.getUser().getIdReference());
      }
   }

   /*******************************************************************************
    ** Register stub non-aggregate backends and tables alongside memory tables.
    *******************************************************************************/
   @BeforeEach
   void registerApiBackend() throws Exception
   {
      QBackendModuleDispatcher.registerBackendModule(new StubApiBackendModule());
      QBackendModuleDispatcher.registerBackendModule(new NullAggregateBackendModule());
      QBackendModuleDispatcher.registerBackendModule(new QueryOnlyBackendModule());

      instance.addBackend(new QBackendMetaData().withName(API_BACKEND).withBackendType(StubApiBackendModule.class));
      instance.addBackend(new QBackendMetaData().withName(NULL_AGGREGATE_BACKEND).withBackendType(NullAggregateBackendModule.class));
      instance.addBackend(new QBackendMetaData().withName(QUERY_ONLY_BACKEND).withBackendType(QueryOnlyBackendModule.class));

      instance.addTable(new QTableMetaData().withName(API_TABLE).withLabel("API Users").withBackendName(API_BACKEND).withPrimaryKeyField("id")
         .withPermissionRules(DataAnalysisTables.permissionRules(API_TABLE))
         .withField(new QFieldMetaData("id", QFieldType.INTEGER))
         .withField(new QFieldMetaData("email", QFieldType.STRING))
         .withField(new QFieldMetaData("created", QFieldType.DATE_TIME)));

      instance.addTable(new QTableMetaData().withName(NULL_AGGREGATE_TABLE).withLabel("Null Aggregate Items").withBackendName(NULL_AGGREGATE_BACKEND).withPrimaryKeyField("id")
         .withPermissionRules(DataAnalysisTables.permissionRules(NULL_AGGREGATE_TABLE))
         .withField(new QFieldMetaData("id", QFieldType.INTEGER)));

      instance.addTable(new QTableMetaData().withName(QUERY_ONLY_TABLE).withLabel("Query Only Orders").withBackendName(QUERY_ONLY_BACKEND).withPrimaryKeyField("id")
         .withPermissionRules(DataAnalysisTables.permissionRules(QUERY_ONLY_TABLE))
         .withField(new QFieldMetaData("id", QFieldType.INTEGER))
         .withField(new QFieldMetaData("created", QFieldType.DATE_TIME)));

      new QInstanceEnricher(instance).enrich();
      QContext.getQSession().withPermissions(API_TABLE + ".read", API_TABLE + ".analyze", NULL_AGGREGATE_TABLE + ".read", NULL_AGGREGATE_TABLE + ".analyze",
         QUERY_ONLY_TABLE + ".read");
   }

   /*******************************************************************************
    ** Stop the HTTP server if started during a test.
    *******************************************************************************/
   @AfterEach
   void stopServer()
   {
      if(server != null)
      {
         server.stop();
      }
      QJavalinImplementation.setSessionCookieHttpOnly(false);
   }

   /*******************************************************************************
    ** Start an ephemeral Javalin server with the real UI API router.
    *******************************************************************************/
   private void startServer() throws Exception
   {
      instance.withInstanceDefaultAuthentication(new QAuthenticationMetaData().withName("http-test").withType(QAuthenticationType.MOCK)
         .withCustomizer(new QCodeReference(Sessions.class)));
      QInstance fixture = instance;
      server = new QApplicationJavalinServer(new AbstractQQQApplication()
      {
         @Override
         public QInstance defineQInstance()
         {
            return (fixture);
         }
      }).withPort(0).withServeFrontendNext(false).withServeFrontendMaterialDashboard(false)
         .withServeLegacyUnversionedMiddlewareAPI(false).withStrictUiApiRoutes(true);
      server.start();
      invoker = UiApiInvoker.forServer(server);
   }

   /*******************************************************************************
    ** Backend support probe, capabilities lookup, permissions catalog and
    ** analyzable table listing all exclude non-aggregate backends cleanly.
    *******************************************************************************/
   @Test
   void nonAggregateTablesExcludedFromCapabilitiesPermissionsAndDefaults() throws Exception
   {
      assertThat(CoreAnalysisBackend.supportsAggregate(instance, instance.getTable("orders"))).isTrue();
      assertThat(CoreAnalysisBackend.supportsAggregate(instance, instance.getTable(API_TABLE))).isFalse();
      assertThat(CoreAnalysisBackend.supportsAggregate(instance, instance.getTable(NULL_AGGREGATE_TABLE))).isFalse();
      assertThat(CoreAnalysisBackend.supportsAggregate(null, instance.getTable("orders"))).isFalse();
      assertThat(CoreAnalysisBackend.supportsAggregate(instance, null)).isFalse();
      assertThat(CoreAnalysisBackend.supportsAggregate(instance, new QTableMetaData().withName("no_backend"))).isFalse();
      assertThat(CoreAnalysisBackend.supportsAggregate(instance, new QTableMetaData().withName("missing_backend").withBackendName("does_not_exist"))).isFalse();

      assertThat(CoreAnalysisBackend.capabilities("orders")).isNotEmpty();
      assertThat(CoreAnalysisBackend.capabilities(API_TABLE)).isEmpty();
      assertThat(CoreAnalysisBackend.capabilities(NULL_AGGREGATE_TABLE)).isEmpty();

      var queryOnlyBackend = new CoreAnalysisBackend(service.getConfigResolver().resolve(QUERY_ONLY_TABLE));
      assertThat(queryOnlyBackend.dateBuckets(QUERY_ONLY_TABLE, null, "created", AnalysisBackend.DateUnit.DAY, ZoneId.of("UTC"))).isEmpty();

      assertThat(DataAnalysisPermissions.canAnalyze(instance.getTable("orders"))).isTrue();
      assertThat(DataAnalysisPermissions.canAnalyze(instance.getTable(API_TABLE))).isFalse();
      assertThat(DataAnalysisPermissions.canAnalyze(instance.getTable(NULL_AGGREGATE_TABLE))).isFalse();

      assertThat(PermissionsHelper.getAllAvailablePermissionNames(instance))
         .contains("orders.analyze", "customer.analyze")
         .doesNotContain(API_TABLE + ".analyze", NULL_AGGREGATE_TABLE + ".analyze", QUERY_ONLY_TABLE + ".analyze");

      assertThat(TableConfigDefaultsProcess.analyzableTables(instance, config))
         .containsExactly("customer", "orders")
         .doesNotContain(API_TABLE, NULL_AGGREGATE_TABLE, QUERY_ONLY_TABLE);
   }

   /*******************************************************************************
    ** Every DataAnalysisService entry point fails closed with QPermissionDeniedException
    ** on a non-aggregate table while aggregate tables continue to work normally.
    *******************************************************************************/
   @Test
   void serviceDeniesNonAggregateTableWithoutThrowingIllegalState() throws Exception
   {
      assertThat(service.capabilities("orders").getFields()).contains("amount");
      assertThat(service.isAvailableField(API_TABLE, "email")).isFalse();

      assertThatThrownBy(() -> service.capabilities(API_TABLE)).isInstanceOf(QPermissionDeniedException.class);
      assertThatThrownBy(() -> service.columnProfile(new ColumnProfileRequest().withTableName(API_TABLE).withFieldName("email")))
         .isInstanceOf(QPermissionDeniedException.class);
      assertThatThrownBy(() -> service.tableProfile(new TableProfileRequest().withTableName(API_TABLE)))
         .isInstanceOf(QPermissionDeniedException.class);
      assertThatThrownBy(() -> service.distinctValues(new DistinctValuesRequest().withTableName(API_TABLE).withFieldName("email")))
         .isInstanceOf(QPermissionDeniedException.class);
      assertThatThrownBy(() -> service.duplicates(new DuplicatesRequest().withTableName(API_TABLE).withFields(List.of("email"))))
         .isInstanceOf(QPermissionDeniedException.class);
      assertThatThrownBy(() -> service.pivot(new PivotRequest().withTableName(API_TABLE).withValues(List.of(new PivotMeasure().withOperator(PivotMeasure.Operator.COUNT)))))
         .isInstanceOf(QPermissionDeniedException.class);
      assertThatThrownBy(() -> service.compare(new CompareRequest().withTableName(API_TABLE).withFields(List.of("email"))))
         .isInstanceOf(QPermissionDeniedException.class);
      assertThatThrownBy(() -> service.shift(new ShiftRequest().withTableName(API_TABLE).withField("email").withDateField("created")))
         .isInstanceOf(QPermissionDeniedException.class);
      assertThatThrownBy(() -> service.correlation(new CorrelationRequest().withTableName(API_TABLE).withFields(List.of("id", "email"))))
         .isInstanceOf(QPermissionDeniedException.class);
      assertThatThrownBy(() -> service.scatter(new ScatterRequest().withTableName(API_TABLE).withXField("id").withYField("id")))
         .isInstanceOf(QPermissionDeniedException.class);
      assertThatThrownBy(() -> service.crosstab(new CrosstabRequest().withTableName(API_TABLE).withRowField("id").withColumnField("email")))
         .isInstanceOf(QPermissionDeniedException.class);
      assertThatThrownBy(() -> service.startExactRun(new ColumnProfileRequest().withTableName(API_TABLE).withFieldName("email")))
         .isInstanceOf(QPermissionDeniedException.class);
   }

   /*******************************************************************************
    ** HTTP /capabilities answers 200 with canAnalyze=false for non-aggregate tables
    ** and 200 with canAnalyze=true for normal tables; analysis operations return 403.
    *******************************************************************************/
   @Test
   void httpCapabilitiesDegradesGracefullyAndAnalysisEndpointsReturn403() throws Exception
   {
      startServer();

      var apiCapabilities = invoker.invoke(new UiApiRequest().withMethod(HttpMethod.GET)
         .withPath(DataAnalysisApi.PREFIX + "/tables/{table}/capabilities").withPathParam("table", API_TABLE)
         .withSessionUUID("analysis-user").withUserTimezone("America/Chicago"));
      assertThat(apiCapabilities.getStatus()).as(apiCapabilities.getBody()).isEqualTo(200);
      JsonNode apiJson = apiCapabilities.getJson();
      assertThat(apiJson.path("tableName").asText()).isEqualTo(API_TABLE);
      assertThat(apiJson.path("tableLabel").asText()).isEqualTo("API Users");
      assertThat(apiJson.path("canAnalyze").asBoolean()).isFalse();
      assertThat(apiJson.path("fields")).isEmpty();
      assertThat(apiJson.path("backendCapabilities")).isEmpty();

      var ordersCapabilities = invoker.invoke(new UiApiRequest().withMethod(HttpMethod.GET)
         .withPath(DataAnalysisApi.PREFIX + "/tables/{table}/capabilities").withPathParam("table", "orders")
         .withSessionUUID("analysis-user").withUserTimezone("America/Chicago"));
      assertThat(ordersCapabilities.getStatus()).as(ordersCapabilities.getBody()).isEqualTo(200);
      assertThat(ordersCapabilities.getJson().path("canAnalyze").asBoolean()).isTrue();
      assertThat(ordersCapabilities.getJson().path("backendCapabilities")).isNotEmpty();

      Map<String, Object> operations = Map.of(
         "/tables/{table}/column-profile", Map.of("fieldName", "email"),
         "/tables/{table}/table-profile", Map.of(),
         "/tables/{table}/distinct-values", Map.of("fieldName", "email"),
         "/tables/{table}/duplicates", Map.of("fields", List.of("email")),
         "/tables/{table}/pivot", Map.of("values", List.of(Map.of("operator", "COUNT"))),
         "/tables/{table}/compare", Map.of("fields", List.of("email")),
         "/tables/{table}/shift", Map.of("field", "email", "dateField", "created"),
         "/tables/{table}/correlation", Map.of("fields", List.of("id", "email")),
         "/tables/{table}/scatter", Map.of("xField", "id", "yField", "id"),
         "/tables/{table}/crosstab", Map.of("rowField", "id", "columnField", "email"));
      for(var entry : operations.entrySet())
      {
         var response = invoker.invoke(new UiApiRequest().withMethod(HttpMethod.POST)
            .withPath(DataAnalysisApi.PREFIX + entry.getKey()).withPathParam("table", API_TABLE)
            .withJsonBody(entry.getValue()).withSessionUUID("analysis-user").withUserTimezone("America/Chicago"));
         assertThat(response.getStatus()).as(entry.getKey() + ": " + response.getBody()).isEqualTo(403);
      }

      var startRun = invoker.invoke(new UiApiRequest().withMethod(HttpMethod.POST)
         .withPath(DataAnalysisApi.PREFIX + "/runs")
         .withJsonBody(Map.of("operation", "COLUMN_PROFILE", "tableName", API_TABLE, "request", Map.of("fieldName", "email")))
         .withSessionUUID("analysis-user").withUserTimezone("America/Chicago"));
      assertThat(startRun.getStatus()).as(startRun.getBody()).isEqualTo(403);
   }
}
