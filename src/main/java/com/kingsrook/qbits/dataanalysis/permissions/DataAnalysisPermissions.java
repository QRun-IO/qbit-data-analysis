/*
 * Copyright (c) 2021-2025 Kingsrook, LLC
 * SPDX-License-Identifier: Apache-2.0
 */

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

package com.kingsrook.qbits.dataanalysis.permissions;


import com.kingsrook.qqq.backend.core.actions.permissions.PermissionsHelper;
import com.kingsrook.qqq.backend.core.actions.permissions.TablePermissionSubType;
import com.kingsrook.qqq.backend.core.context.QContext;
import com.kingsrook.qqq.backend.core.model.actions.tables.query.QueryInput;
import com.kingsrook.qqq.backend.core.model.metadata.tables.QTableMetaData;


/*******************************************************************************
 ** Data Analysis permissions through the core table feature registry.
 *******************************************************************************/
public final class DataAnalysisPermissions
{
   public static final String ADMIN = "data_analysis.admin";
   public static final String SAVED_READ = "data_analysis.saved.read";



   /*******************************************************************************
    ** Utility class.
    *******************************************************************************/
   private DataAnalysisPermissions()
   {
   }



   /*******************************************************************************
    ** The permission suffix of the "analyze" table feature, registered with core
    ** TableFeaturePermissionsMetaData by the producer. Core derives the permission name
    ** (the table's effective permission base plus this suffix), the permission catalog
    ** and the check, so nothing here repeats that logic.
    *******************************************************************************/
   public static final String ANALYZE_FEATURE = "analyze";



   /*******************************************************************************
    ** Analysis always needs its explicit analyze feature permission, checked by core
    ** (PermissionsHelper.hasTableFeaturePermission); READ follows instance enforcement.
    *******************************************************************************/
   public static boolean canAnalyze(QTableMetaData table)
   {
      boolean read = !Boolean.TRUE.equals(QContext.getQInstance().getEnforcePermissionsInCoreActions())
         || PermissionsHelper.hasTablePermission(new QueryInput(table.getName()), table.getName(), TablePermissionSubType.READ);
      return (read && PermissionsHelper.hasTableFeaturePermission(QContext.getQInstance(), QContext.getQSession(), table, ANALYZE_FEATURE));
   }
}
