/*
 * Copyright (c) 2026 Contributors to the Eclipse Foundation.
 * Copyright (c) 2023 Oracle and/or its affiliates. All rights reserved.
 *
 * This program and the accompanying materials are made available under the
 * terms of the Eclipse Public License v. 2.0, which is available at
 * http://www.eclipse.org/legal/epl-2.0.
 *
 * This Source Code may also be made available under the following Secondary
 * Licenses when the conditions for such availability set forth in the
 * Eclipse Public License v. 2.0 are satisfied: GNU General Public License,
 * version 2 with the GNU Classpath Exception, which is available at
 * https://www.gnu.org/software/classpath/license.html.
 *
 * SPDX-License-Identifier: EPL-2.0 OR GPL-2.0 WITH Classpath-exception-2.0
 */

package org.glassfish.tyrus.test.artifacts;

import java.io.File;
import java.io.IOException;
import java.util.Map;
import java.util.Properties;

import org.apache.maven.model.Model;
import org.codehaus.plexus.util.xml.pull.XmlPullParserException;
import org.junit.Assert;
import org.junit.Test;

public class ArchetypesTest {
    private static final String TYRUS_PROJECT_POM = System.getProperty("tyrusProjectPomXml");
    private static final String[] ARCHETYPE_POMS = {
        System.getProperty("archetypesPomXml"),
    };

    @Test
    public void testPropertiesVersion() throws XmlPullParserException, IOException {
        Properties properties = MavenUtil.getModelFromFile(TYRUS_PROJECT_POM).getProperties();
//        System.out.println(properties);
        TestResult testResult = new TestResult();
        for (String pom : ARCHETYPE_POMS) {
            File pomFile = new File(pom);
            Assert.assertTrue("The pom file " + pom + " does not exist", pomFile.exists());
            Assert.assertTrue("The pom file " + pom + " cannot be read", pomFile.canRead());

            boolean failed = false;
            Model pomModel = MavenUtil.getModelFromFile(pom);
            Properties pomProperties = pomModel.getProperties();
            for (Map.Entry<Object, Object> pomEntry : pomProperties.entrySet()) {
                // Update the names with the ones in Tyrus
                Map.Entry<Object, Object> updatedEntry = updateEntry(pomEntry);
                // Check the properties are there
                if (properties.getProperty(updatedEntry.getKey().toString()) == null) {
                    testResult.ok().append("Property ")
                            .append(pomEntry.getKey().toString())
                            .append(" from ").append(pom).println(" not in Tyrus");
                    failed = true;
                } else if (!properties.getProperty(updatedEntry.getKey().toString()).equals(updatedEntry.getValue())) {
                    /* check the values */
                    testResult.exception().append("The property ")
                            .append(pomEntry.getKey().toString())
                            .append(" in archetype pom ")
                            .append(pom)
                            .append(" not equals Tyrus ")
                            .println(properties.getProperty(pomEntry.getKey().toString()));
                    failed = true;
                } else {
                    testResult.ok().append("The property ")
                            .append(pomEntry.getKey().toString())
                            .append(" in archetype pom ")
                            .append(pom)
                            .append(" is equal to Tyrus ")
                            .println(properties.getProperty(pomEntry.getKey().toString()));
                }
            }
            if (!failed) {
                testResult.ok().append("The properties in archetype pom ").append(pom).println(" equals Tyrus");
            }
        }

        if (!testResult.result()) {
            Assert.fail();
        }
    }

    private Map.Entry<Object, Object> updateEntry(Map.Entry<Object, Object> pomEntry) {
        if (pomEntry.getKey().equals("junit-jupiter.version")) {
            return new Map.Entry<Object, Object>() {
                @Override
                public Object getKey() {
                    return "junit5.version";
                }

                @Override
                public Object getValue() {
                    return pomEntry.getValue();
                }

                @Override
                public Object setValue(Object value) {
                    return value;
                }
            };
        }
        return pomEntry;
    }
}
