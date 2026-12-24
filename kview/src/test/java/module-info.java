/*
 * Copyright © 2015 Integrated Knowledge Management (support@ikm.dev)
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
module dev.ikm.komet.kview.test {

    requires org.testfx.core;
    requires org.testfx.junit5;
    requires org.testfx.monocle;
    requires org.junit.jupiter;
    requires dev.ikm.komet.framework;
    requires dev.ikm.komet.kview;
    requires dev.ikm.komet.preferences;
    requires dev.ikm.komet.layout;
    requires dev.ikm.komet.navigator;
    requires dev.ikm.tinkar.entity;
    requires org.eclipse.collections.api;
    requires dev.ikm.tinkar.common;
    requires dev.ikm.tinkar.terms;
    requires dev.ikm.tinkar.schema;
    requires dev.ikm.jpms.protobuf;
    requires org.carlfx.axonic;
    requires org.carlfx.cognitive;

    exports dev.ikm.komet.kview.mvvm.login;
    opens dev.ikm.komet.kview.mvvm.login;

    /**
     * 3rd party libs
     */
    requires org.slf4j;
    requires org.junit.jupiter.engine;
    requires org.junit.jupiter.params;
    requires org.junit.jupiter.api;
    requires one.jpro.platform.auth.core;
    requires one.jpro.platform.file;
    requires dev.ikm.jpms.jgit;
    opens dev.ikm.komet.kview.state.test to org.junit.platform.commons;
    opens dev.ikm.komet.kview.klwindows.test to org.junit.platform.commons;

    exports dev.ikm.komet.kview.state.test;
    exports dev.ikm.komet.kview.mvvm.viewmodel.test;
    opens dev.ikm.komet.kview.mvvm.viewmodel.test;

    exports dev.ikm.komet.kview.controls.test;
    opens dev.ikm.komet.kview.controls.test;

    exports dev.ikm.komet.kview.mvvm.view.changeset.exchange.test;
    opens dev.ikm.komet.kview.mvvm.view.changeset.exchange.test;

    exports dev.ikm.komet.kview.mvvm.view.changeset.test;
    opens dev.ikm.komet.kview.mvvm.view.changeset.test;

    exports dev.ikm.komet.kview.mvvm.view.genpurpose.test;
    opens dev.ikm.komet.kview.mvvm.view.genpurpose.test;

    exports dev.ikm.komet.kview.mvvm.view.navigation.test;
    opens dev.ikm.komet.kview.mvvm.view.navigation.test;

    exports dev.ikm.komet.kview.mvvm.view.search.test;
    opens dev.ikm.komet.kview.mvvm.view.search.test;

    exports dev.ikm.komet.kview.storage.test;
    opens dev.ikm.komet.kview.storage.test;

    exports dev.ikm.komet.kview.mvvm.view.settings.test;
    opens dev.ikm.komet.kview.mvvm.view.settings.test;

    uses dev.ikm.tinkar.events.EvtBus;
    // A kind of file made for the tests of the Import Dataset dialog, found as a plugin's kind is
    provides dev.ikm.komet.layout.storage.KlFileImportProvider with dev.ikm.komet.kview.mvvm.view.changeset.test.DroppedTrialKind;
}
