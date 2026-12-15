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
package dev.ikm.komet.reasoner.ui;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import dev.ikm.tinkar.common.service.TrackingCallable;
import org.eclipse.collections.api.set.primitive.LongSet;
import dev.ikm.tinkar.reasoner.service.ClassifierResults;
import dev.ikm.tinkar.reasoner.service.ReasonerService;

public class ProcessResultsTask extends TrackingCallable<ClassifierResults> {

	private static final Logger LOG = LoggerFactory.getLogger(ProcessResultsTask.class);

	private final ReasonerService reasonerService;

	private final LongSet writtenElsewhere;

	public ProcessResultsTask(ReasonerService reasonerService) {
		this(reasonerService, null);
	}

	/**
	 * @param reasonerService  the reasoner whose results to write
	 * @param writtenElsewhere the concepts whose inferred results were written since the reasoner's
	 *                         last write by something else, or null when that cannot be told and
	 *                         every concept's results are to be compared
	 */
	public ProcessResultsTask(ReasonerService reasonerService, LongSet writtenElsewhere) {
		super(false, true);
		this.reasonerService = reasonerService;
		this.writtenElsewhere = writtenElsewhere;
		updateTitle("Processing and writing reasoner results");
	}

	@Override
	protected ClassifierResults compute() throws Exception {
		updateMessage("Getting classified results");
		LOG.info("Getting classified results...");
		ClassifierResults classifierResults = writtenElsewhere == null
				? reasonerService.writeInferredResults(this)
				: reasonerService.writeInferredResults(this, writtenElsewhere);
		updateMessage("Processed results in " + durationString());
		return classifierResults;
	}
	
}
