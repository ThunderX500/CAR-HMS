package seg3x02.carhms

import org.junit.platform.suite.api.ConfigurationParameter
import org.junit.platform.suite.api.IncludeEngines
import org.junit.platform.suite.api.SelectClasspathResource
import org.junit.platform.suite.api.Suite

@Suite
@IncludeEngines("cucumber")
@SelectClasspathResource("contracts")
@ConfigurationParameter(key = "cucumber.glue", value = "seg3x02.carhms")
@ConfigurationParameter(key = "cucumber.plugin", value = "pretty")
class RunCucumberTest
