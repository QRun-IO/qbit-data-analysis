package com.example;

import com.kingsrook.qqq.backend.core.model.metadata.QInstance;
import java.util.Properties;
import java.util.jar.JarFile;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class ConsumerTest
{
   @Test void loadsPublishedArtifacts() throws Exception
   {
      assertTrue(QInstance.class.getProtectionDomain().getCodeSource().getLocation()
         .getPath().endsWith("/qqq-backend-core/4.3.1/qqq-backend-core-4.3.1.jar"));
      Class<?> type = Class.forName("com.kingsrook.qbits.dataanalysis.DataAnalysisQBitProducer");
      var source = type.getProtectionDomain().getCodeSource().getLocation();
      assertTrue(source.getPath().endsWith("/qbit-data-analysis/0.3.0/qbit-data-analysis-0.3.0.jar"));
      try(JarFile jar = new JarFile(new java.io.File(source.toURI())))
      {
         var props = new Properties();
         try(var input = jar.getInputStream(jar.getJarEntry("META-INF/maven/com.kingsrook.qbits/qbit-data-analysis/pom.properties")))
         {
            props.load(input);
         }
         assertEquals("com.kingsrook.qbits", props.getProperty("groupId"));
         assertEquals("qbit-data-analysis", props.getProperty("artifactId"));
         assertEquals("0.3.0", props.getProperty("version"));
      }
   }

   @Test void publishedRuntimeVersion() throws Exception
   {
      var metadata = new com.kingsrook.qbits.dataanalysis.DataAnalysisQBitProducer().getQBitMetaData();
      assertEquals("0.3.0", metadata.getVersion());
   }
}
