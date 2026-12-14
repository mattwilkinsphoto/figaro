"""In-memory negative controls for the Linux/server evidence audit."""
from pathlib import Path
import hashlib
import io
import os
import sys
import tarfile
import unittest
from unittest.mock import patch, mock_open
from urllib.error import HTTPError
import xml.etree.ElementTree as ET
sys.path.insert(0,str(Path(__file__).resolve().parent/'sbt-worker-repair'))
import stock_linux as stock
from stock_linux import check_ci_scope,check_pid,check_slow,client_command,client_output,persistent_steps,IDENTITY,PID

class LauncherInputTest(unittest.TestCase):
    def setUp(self):
        self.launcher = Path('fresh') / 'sbt-launch-2.0.11.jar'
        self.cached = Path('runner') / 'figaro-sbt-launch-2.0.11.jar'
        self.pin = hashlib.sha256(b'launcher').hexdigest()
        for context in (patch.dict(os.environ, RUNNER_TEMP='runner', FIGARO_VALIDATION_DOWNLOAD_CACHE=''),
                        patch.dict(stock.LAUNCHERS, {'2.0.11': self.pin}),
                        patch.object(Path, 'is_symlink', return_value=False),
                        patch.object(stock, 'access'), patch('builtins.print')):
            self.enterContext(context)
        self.hit = self.enterContext(patch.object(Path, 'exists', return_value=False))
        self.output = self.enterContext(patch.object(Path, 'open', mock_open()))
        self.copy = self.enterContext(patch.object(stock, 'copy_file'))
        self.evidence = self.enterContext(patch.object(stock, 'write'))
        self.request = self.enterContext(patch('urllib.request.urlopen'))

    def archive(self, contents):
        buf = io.BytesIO()
        with tarfile.open(fileobj=buf, mode='w:gz') as dist:
            for data in contents:
                member = tarfile.TarInfo('sbt/bin/sbt-launch.jar')
                member.size = len(data)
                dist.addfile(member, io.BytesIO(data))
        buf.seek(0)
        return buf

    def test_distribution_must_pass_original_archive_and_launcher_pins(self):
        archive = self.archive([b'launcher'])
        with patch.object(stock, 'download') as fetch, patch.object(stock.tarfile, 'open',
                return_value=tarfile.open(fileobj=archive, mode='r:gz')):
            stock.ci_launcher(self.launcher)
            fetch.assert_called_once_with(stock.DIST_URL, self.launcher.parent / 'sbt-2.0.11.tgz', stock.DIST_SHA)
        self.output().write.assert_called_once_with(b'launcher')
        self.copy.assert_called_once_with(self.launcher, self.cached)
        self.assertEqual(self.evidence.call_args.args[1]['sha256'], self.pin)

    def test_hit_reverifies_bytes_without_network(self):
        self.hit.return_value = True
        with patch.object(Path, 'read_bytes', return_value=b'launcher'):
            stock.ci_launcher(self.launcher)
        self.request.assert_not_called()
        self.copy.assert_not_called()
        self.output().write.assert_called_once_with(b'launcher')
        self.assertEqual(self.evidence.call_args.args[1]['source'], 'cache')

    def test_bad_cache_fails_without_fallback(self):
        self.hit.return_value = True
        with patch.object(Path, 'read_bytes', return_value=b'changed'), self.assertRaisesRegex(ValueError, 'cache'):
            stock.ci_launcher(self.launcher)
        with patch.object(Path, 'is_symlink', return_value=True), self.assertRaisesRegex(ValueError, 'symlink'):
            stock.ci_launcher(self.launcher)
        self.request.assert_not_called()
        self.output.assert_not_called()

    def test_download_errors_never_become_success(self):
        self.request.return_value = io.BytesIO(b'bad archive')
        with self.assertRaisesRegex(ValueError, 'Unexpected upstream bytes'):
            stock.ci_launcher(self.launcher)
        self.request.reset_mock()
        self.request.side_effect = HTTPError(stock.DIST_URL, 429, 'rate limited', {}, None)
        self.addCleanup(self.request.side_effect.close)
        with self.assertRaises(HTTPError):
            stock.ci_launcher(self.launcher)
        self.request.assert_called_once_with(stock.DIST_URL, timeout=60)
        self.output.assert_not_called()
        self.copy.assert_not_called()

    def test_wrong_missing_or_duplicate_jar_refused(self):
        for contents in ([b'wrong'], [], [b'launcher'] * 2):
            archive = self.archive(contents)
            with patch.object(stock, 'download'), patch.object(stock.tarfile, 'open',
                    return_value=tarfile.open(fileobj=archive, mode='r:gz')), self.assertRaises(ValueError):
                stock.ci_launcher(self.launcher)
        self.output.assert_not_called()
        self.copy.assert_not_called()


class LauncherWorkflowTest(unittest.TestCase):
    def test_named_gate_caches_just_the_versioned_pinned_launcher(self):
        workflow = (stock.ROOT / '.github/workflows/ci.yml').read_text()
        job = workflow.split('  named-direct-launcher-tests:', 1)[1].split('  research-reference-integrity:', 1)[0]
        self.assertEqual(job.count('actions/cache@'), 1)
        block = job.split('actions/cache@', 1)[1].split('      - name:', 1)[0]
        self.assertEqual([line.strip() for line in block.split('with:', 1)[1].strip().splitlines()], [
            'path: ${{ runner.temp }}/figaro-sbt-launch-2.0.11.jar',
            'key: figaro-sbt-launch-2.0.11-' + stock.LAUNCHERS['2.0.11']])


class ServerEvidenceTest(unittest.TestCase):
    def test_named_stock_gate_scope(self):
        env={'GITHUB_ACTIONS':'true','GITHUB_WORKFLOW':'Java 17, Scala 3, and sbt 2 modernization'}
        check_ci_scope(True,'direct','',env,'sbt.version=2.0.11\n')
        for mode,environment,selector in [('server',env,'sbt.version=2.0.11'),
          ('direct',{},'sbt.version=2.0.11'),('direct',dict(env,GITHUB_WORKFLOW='publication'),'sbt.version=2.0.11'),
          ('direct',env,'sbt.version=2.0.8'),('direct',env,'sbt.version=2.0.11\nsbt.version=2.0.8')]:
            with self.assertRaises(ValueError):check_ci_scope(True,mode,'main',environment,selector)
    def test_historical_experiment_remains_branch_only(self):
        check_ci_scope(False,'direct','codex/stock-sbt-2-0-11-validation',{},'sbt.version=2.0.8')
        with self.assertRaises(ValueError):check_ci_scope(False,'direct','main',{},'sbt.version=2.0.11')
    def test_full_tests_use_setting_not_inline_args(self):
        for _,task,code,_ in persistent_steps():
            if code==0:
                self.assertTrue(task.endswith(';testFull'))
                self.assertIn('Tests.Argument("-oD", "-z", "event-")',task)
                self.assertNotIn('testFull --',task)
    def test_negative_controls_reset_filter(self):
        for _,task,code,_ in persistent_steps():
            if code==1:
                self.assertTrue(task.startswith('set Test / testOptions := Seq(Tests.Argument("-oD"));'))
                self.assertNotIn('event-',task)
    def test_client_sequence_keeps_test_last(self):
        self.assertEqual(client_command('testOnly WorkerEvents'),';'+IDENTITY+';'+PID+';testOnly WorkerEvents')
    def test_client_terminal_normalization(self):
        self.assertEqual(check_pid(client_output('\x1b[0JFIGARO_SERVER_PID=123\n')),123)
    def fixture(self):
        r=ET.Element('testsuite',name='ManyTests',tests='40',failures='1',errors='0',skipped='0')
        for i in range(1,41):
            c=ET.SubElement(r,'testcase',name='test '+str(i))
            if i==40:ET.SubElement(c,'failure')
        return r
    def test_same_pid_required(self):self.assertEqual(check_pid('FIGARO_SERVER_PID=123\n',123),123)
    def test_restart_rejected(self):
        with self.assertRaises(ValueError):check_pid('FIGARO_SERVER_PID=124\n',123)
    def test_missing_pid_rejected(self):
        with self.assertRaises(ValueError):check_pid('successful exit')
    def test_ambiguous_pid_rejected(self):
        with self.assertRaises(ValueError):check_pid('FIGARO_SERVER_PID=123\nFIGARO_SERVER_PID=123\n')
    def test_complete_slow_listener(self):check_slow([self.fixture()])
    def test_missing_last_event_rejected(self):
        r=self.fixture();r.remove(r[-1])
        with self.assertRaises(ValueError):check_slow([r])
    def test_final_failure_required(self):
        r=self.fixture();r[-1].remove(r[-1][0])
        with self.assertRaises(ValueError):check_slow([r])
    def test_false_green_count_rejected(self):
        r=self.fixture();r.set('failures','0')
        with self.assertRaises(ValueError):check_slow([r])
    def test_duplicate_identity_rejected(self):
        r=self.fixture();r[0].set('name','test 2')
        with self.assertRaises(ValueError):check_slow([r])

if __name__=='__main__':unittest.main()
