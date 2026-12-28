"""Summarize actual Android JUnit results after Gradle has succeeded."""
import json
import pathlib
import sys
import xml.etree.ElementTree as ET

project=pathlib.Path(sys.argv[1])
dest=pathlib.Path(sys.argv[2])
xmls=sorted(project.glob("app/build/test-results/testDebugUnitTest/TEST-*.xml"))
assert xmls, "No Android JVM test reports found"
cases=[]
for path in xmls:
    root=ET.parse(path).getroot()
    for case in root.iter("testcase"):
        cases.append({"suite":case.get("classname",""),"name":case.get("name",""),
                      "outcome":"failed" if case.find("failure") is not None or case.find("error") is not None else "skipped" if case.find("skipped") is not None else "passed"})
required={"BrowserIntakePhase1Test","BrowserLinkPhase2Test","BrowserWebPhase3Test","HttpPlanPhase4Test","HttpRangeFixturePhase4Test","UiRulesPhase5Test","ConnectQueuePhase6Test","FinalRulesPhase7Test","PolishSprintRulesTest","PolishPaletteSprint2Test","TransferMetricsSprint3Test","ReceiveFinalizeSprint3Test","PairingRulesPhase1Test","SyncRulesPhase2Test","SyncQueueRulesPhase3Test","ConnectUiPolishRulesTest","ConnectProgressRulesTest","ConnectControlRulesTest","ConnectRecoveryRulesTest"}
passed={case["suite"].rsplit(".",1)[-1] for case in cases if case["outcome"]=="passed"}
assert required<=passed, "Missing passing phase suites: "+str(required-passed)
assert all(case["outcome"]!="failed" for case in cases), "Unexpected failed test"
report={"android_version":"1.0.2","test_type":"JVM unit tests","total":len(cases),"passed":sum(c["outcome"]=="passed" for c in cases),"skipped":sum(c["outcome"]=="skipped" for c in cases),"failed":sum(c["outcome"]=="failed" for c in cases),"required_suites_passed":sorted(required),"device_tests":"not executed","cases":cases}
dest.parent.mkdir(parents=True,exist_ok=True)
dest.write_text(json.dumps(report,indent=2)+"\n")
print(json.dumps({k:v for k,v in report.items() if k!="cases"},indent=2))
