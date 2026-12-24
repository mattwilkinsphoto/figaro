"""In-memory release guard tests: never access a key, token, or network."""
import io
import json
from pathlib import Path
import unittest
from unittest.mock import patch
from zipfile import ZipFile
import central_release as central
from build_release_bundle import archive_bytes

POM = f'''<project xmlns="http://maven.apache.org/POM/4.0.0">
<groupId>io.github.mattwilkinsphoto</groupId><artifactId>figaro_3</artifactId><version>{central.VERSION}</version>
<name>Figaro</name><description>Probabilistic programming</description><url>https://github.com/mattwilkinsphoto/figaro</url>
<licenses><license><name>Figaro License</name><url>https://github.com/mattwilkinsphoto/figaro/blob/main/LICENSE</url></license></licenses>
<developers><developer><name>Figaro contributors</name></developer></developers>
<scm><url>https://github.com/mattwilkinsphoto/figaro</url><connection>scm:git:https://github.com/mattwilkinsphoto/figaro.git</connection></scm>
</project>'''.encode()
ID = '12345678-abcd-1234-abcd-123456789abc'


def fixture(**changes):
    payload = {'maven/'+central.PREFIX+f'figaro_3-{central.VERSION}'+suffix:
               POM if suffix == '.pom' else b'test artifact '+suffix.encode()
               for suffix in ('.jar', '-sources.jar', '-javadoc.jar', '.pom')}
    record = dict(version=central.VERSION, sourceRevision=central.REVISION,
                  candidate=False, dirtySource=False,
                  artifactSha256={name: central.digest(data) for name, data in payload.items()})
    record.update(changes)
    payload['release.json'] = json.dumps(record).encode()
    return archive_bytes(payload)


class CentralTests(unittest.TestCase):
    def test_dispatch_and_consumers_are_isolated(self):
        workflow = (Path(__file__).resolve().parents[1] / '.github/workflows/maven-central.yml').read_text()
        self.assertIn("github.event_name == 'workflow_dispatch' && github.ref == 'refs/heads/main'", workflow)
        self.assertIn("options: ['7.8.0', '6.1.2']", workflow)
        self.assertIn("FIGARO_CENTRAL_VERSION: ${{ inputs.version }}", workflow)
        current, maintenance = workflow.split('      - name: Resolve and test the 6.1.2')
        self.assertIn("if: (inputs.action == 'publish' || inputs.action == 'verify') && inputs.version == '7.8.0'", current)
        self.assertIn('FIGARO_VERSION: 7.8.0', current)
        self.assertIn('FIGARO_EXPECTED_SHA256: 2ddc17a674d01eb24846a801f2d39fda97d57b8ae0722be2a8e6866809c6dac8', current)
        self.assertEqual(current.count('runMain '), 12)
        self.assertIn("if: (inputs.action == 'publish' || inputs.action == 'verify') && inputs.version == '6.1.2'", maintenance)
        self.assertIn("FIGARO_CENTRAL_ONLY: 'true'", maintenance)
        self.assertIn('FIGARO_VERSION: 6.1.2', maintenance)
        self.assertIn('FIGARO_EXPECTED_SHA256: 45181d39deab4abe329e3fba3fbc068e427532f149d9a502de975dbae1760b57', maintenance)
        self.assertIn('clean; update; runMain FigaroConsumerCheck', maintenance)
        self.assertIn('runMain ImportanceEvidenceConsumerCheck', maintenance)
        self.assertEqual(maintenance.count('runMain '), 2)

    def test_release_pins_follow_version(self):
        pins = {
            '7.8.0': ('c15493f7efcac10b1db01b01fbac65b410a2b6e3',
                      '68887870d6de988432db2bf40f2802e402842d1460a196386a46c12255cb57d4'),
            '6.1.2': ('f2c002aedc63d7aaf597ee29de9d677240236de6',
                      'edb1e85d372e23ca568783fa231e102167c513ad8248d44cb4e1aa92f522ca35'),
        }
        self.assertEqual((central.REVISION, central.RELEASE_SHA), pins[central.VERSION])
        self.assertIn('/'+central.VERSION+'/', central.PREFIX)

    def test_current_release_still_requires_exact_main_source(self):
        with patch.object(central, 'VERSION', '7.8.0'), patch.object(central, 'require_push_ci') as check:
            central.require_release_ci()
            check.assert_called_once_with('main', central.REVISION)

    def test_maintenance_requires_both_successful_pushes_and_exact_tag(self):
        publisher = 'd'*40
        source = 'f2c002aedc63d7aaf597ee29de9d677240236de6'
        env = dict(GITHUB_REF='refs/heads/main', GITHUB_REPOSITORY=central.REPO,
                   GITHUB_EVENT_NAME='workflow_dispatch', GITHUB_SHA=publisher)
        runs = [dict(headBranch=branch, headSha=sha, event='push', conclusion='success')
                for branch, sha in [('release/6.1.x', source), ('main', publisher)]]
        tag = {'object': {'type': 'commit', 'sha': source}}
        def query(args):
            if args[1] == 'api':
                self.assertEqual(args[2], f'repos/{central.REPO}/git/ref/tags/v6.1.2')
                return json.dumps(tag)
            self.assertEqual(args[args.index('--workflow')+1], 'ci.yml')
            self.assertEqual(args[args.index('--repo')+1], central.REPO)
            sha = args[args.index('--commit')+1]
            return json.dumps([runs[[source, publisher].index(sha)]])
        with patch.dict(central.os.environ, env), patch.object(central, 'VERSION', '6.1.2'), \
                patch.object(central, 'REVISION', source), patch.object(central, 'command', side_effect=query) as cli:
            central.require_release_ci()
            self.assertEqual(cli.call_count, 3)
            for run in runs:
                for bad in (dict(headBranch='codex/test'), dict(headSha='0'*40),
                            dict(event='workflow_dispatch'), dict(event='pull_request'),
                            dict(conclusion='failure'), dict(conclusion=None)):
                    with self.subTest(run=run.copy(), bad=bad), patch.dict(run, bad), self.assertRaises(RuntimeError):
                        central.require_release_ci()
            with patch.dict(tag['object'], sha=publisher), self.assertRaises(RuntimeError):
                central.require_release_ci()
            for bad in (dict(GITHUB_REF='refs/heads/release/6.1.x'), dict(GITHUB_REPOSITORY='other/repo'),
                        dict(GITHUB_EVENT_NAME='push'), dict(GITHUB_SHA='')):
                with patch.dict(central.os.environ, bad), self.assertRaises((ValueError, RuntimeError)):
                    central.require_release_ci()

    def test_empty_ci_history_refused(self):
        with patch.object(central, 'command', return_value=b'[]'), self.assertRaises(RuntimeError):
            central.require_push_ci('release/6.1.x', central.REVISION)

    def test_current_release_runs_all_twelve_central_only_consumers(self):
        workflow = (Path(__file__).resolve().parents[1] / '.github/workflows/maven-central.yml').read_text()
        workflow = workflow.split('      - name: Resolve and test the 6.1.2')[0]
        self.assertIn('FIGARO_VERSION: 7.8.0', workflow)
        for flag in ('FIGARO_CENTRAL_ONLY', 'FIGARO_CAPABILITY_CHECK', 'FIGARO_BUDGET_CHECK', 'FIGARO_FIXED_BUDGET_CHECK', 'FIGARO_GUIDED_FIXED_CHECK'):
            self.assertIn(flag + ": 'true'", workflow)
        self.assertIn('clean; update; runMain FigaroConsumerCheck', workflow)
        for main in ('FigaroConsumerCheck', 'IntegrationConsumerCheck', 'CapabilityConsumerCheck', 'BudgetConsumerCheck', 'FixedBudgetConsumerCheck', 'GuidedFixedBudgetConsumerCheck', 'DiagnosticConsumerCheck', 'ImportanceEvidenceConsumerCheck', 'FisstConsumerCheck', 'FiniteHorizonConsumerCheck', 'FiniteHorizonPOMDPConsumerCheck', 'ValueOfInformationConsumerCheck'):
            self.assertIn('runMain ' + main, workflow)

    def test_status_checks_identity_and_only_reads_the_requested_deployment(self):
        for state in ('VALIDATED', 'FAILED', 'PUBLISHED'):
            value = dict(deploymentId=ID, deploymentName=central.DEPLOYMENT_NAME,
                         deploymentState=state, purls=[central.PURL], errors={'sample': ['reason']})
            with patch.object(central, 'portal_request', return_value=json.dumps(value)) as request, \
                    patch('builtins.print') as output:
                central.inspect_status(ID, 'test')
                request.assert_called_once_with('status?id='+ID, 'test')
                self.assertEqual('reason' in str(output.call_args_list), state == 'FAILED')
            value['deploymentName'] = 'different'
            with patch.object(central, 'portal_request', return_value=json.dumps(value)), \
                    patch('builtins.print') as output, self.assertRaises(ValueError):
                central.inspect_status(ID, 'test')
            self.assertNotIn('reason', str(output.call_args_list))

    def test_status_mode_never_publishes(self):
        with patch.object(central.os, 'name', 'posix'), \
                patch.dict(central.os.environ, MAVEN_CENTRAL_USERNAME='sample', MAVEN_CENTRAL_PASSWORD='sample'), \
                patch('sys.argv', ['cli', 'status', '--deployment', ID, '--output', 'unused']), \
                patch.object(central, 'Path') as path, \
                patch.object(central, 'command', return_value=json.dumps(dict(draft=False, prerelease=False))), \
                patch.object(central, 'require_release_ci'), patch.object(central, 'approved_payload'), \
                patch.object(central, 'inspect_status') as inspect, patch.object(central, 'portal_request') as request:
            central.main()
            inspect.assert_called_once()
            self.assertEqual(inspect.call_args.args[0], ID)
            request.assert_not_called()

    def test_approved_bundle(self):
        packed = fixture()
        with patch.object(central, 'RELEASE_SHA', central.digest(packed)):
            payload = central.approved_payload(packed)
        self.assertEqual(len(payload), 4)
        self.assertTrue(all(name.startswith('io/github/') for name in payload))
        self.assertFalse(any('fat' in name for name in payload))

    def test_wrong_bundle_digest(self):
        with self.assertRaises(ValueError):
            central.approved_payload(fixture())

    def test_dirty_candidate_revision_and_version_refused(self):
        for changes in ({'candidate': True}, {'dirtySource': True},
                        {'sourceRevision': '0'*40}, {'version': '6.2.0'}):
            packed = fixture(**changes)
            with patch.object(central, 'RELEASE_SHA', central.digest(packed)):
                with self.assertRaises(ValueError):
                    central.approved_payload(packed)

    def test_payload_hash_checked(self):
        packed = fixture(artifactSha256={'maven/'+central.PREFIX+f'figaro_3-{central.VERSION}.jar': '0'*64})
        with patch.object(central, 'RELEASE_SHA', central.digest(packed)):
            with self.assertRaises(ValueError):
                central.approved_payload(packed)

    def test_required_pom_fields(self):
        central.check_metadata(POM)
        for bad in (POM.replace(central.VERSION.encode(), b'0.0.0'), POM.replace(b'<name>Figaro</name>', b''),
                    POM.replace(b'<name>Figaro contributors</name>', b'')):
            with self.assertRaises(ValueError):
                central.check_metadata(bad)

    def test_signatures_and_checksums(self):
        data = {'group/file.jar': b'jar', 'group/file.pom': b'pom'}
        signed = central.signed_payload(data, lambda name, content: b'-----BEGIN PGP SIGNATURE-----\ntest')
        self.assertEqual(len(signed), 12)
        for name, value in data.items():
            self.assertEqual(signed[name], value)
            for algorithm in ('md5', 'sha1', 'sha256', 'sha512'):
                self.assertEqual(signed[name+'.'+algorithm], (central.digest(value, algorithm)+'\n').encode())
        with ZipFile(io.BytesIO(archive_bytes(signed))) as archive:
            self.assertEqual(set(archive.namelist()), set(signed))

    def test_missing_signature_refused(self):
        with self.assertRaises(ValueError):
            central.signed_payload({'a.jar': b'x'}, lambda name, value: b'')

    def test_deployment_id_validation(self):
        self.assertEqual(central.deployment_id(ID), ID)
        for value in ('', '../deployments', ID+'?x=y', 'not-a-uuid'):
            with self.assertRaises(ValueError):
                central.deployment_id(value)

    def test_deployment_identity_and_coordinates(self):
        status = dict(deploymentId=ID, deploymentName=central.DEPLOYMENT_NAME,
                      deploymentState='VALIDATED', purls=[central.PURL])
        central.check_deployment(status, ID)
        for change in ({'deploymentId': 'other'}, {'deploymentName': 'other'},
                       {'purls': []}, {'purls': [central.PURL, 'pkg:maven/other/x@1']}):
            with self.assertRaises(ValueError):
                central.check_deployment(dict(status, **change), ID)

    def test_no_authenticated_redirect(self):
        with self.assertRaises(RuntimeError):
            central.NoRedirect().redirect_request(None, None, 302, '', {}, 'https://other.example/')

    def test_post_publication_coordinates_may_be_unavailable(self):
        for state in ('PUBLISHING', 'PUBLISHED'):
            for missing in (None, []):
                central.check_deployment(dict(deploymentId=ID, deploymentName=central.DEPLOYMENT_NAME,
                                              deploymentState=state, purls=missing), ID)
            with self.assertRaises(ValueError):
                central.check_deployment(dict(deploymentId=ID, deploymentName=central.DEPLOYMENT_NAME,
                                              deploymentState=state, purls=['pkg:maven/wrong/x@1']), ID)

    def test_validation_failure_stops_without_publish(self):
        with patch.object(central, 'status_of', return_value={'deploymentState': 'FAILED', 'errors': {'test': ['invalid signature']}}), patch.object(central.time, 'sleep') as sleep, patch('builtins.print'):
            with self.assertRaises(RuntimeError):
                central.wait_status(ID, 'not-a-token', {'VALIDATED'})
            sleep.assert_not_called()

    def test_validation_wait_is_bounded(self):
        with patch.object(central, 'status_of', return_value={'deploymentState': 'PENDING'}) as status, patch.object(central.time, 'sleep'), patch('builtins.print'):
            with self.assertRaises(RuntimeError):
                central.wait_status(ID, 'not-a-token', {'VALIDATED'})
            self.assertEqual(status.call_count, 40)

    def test_verified_bytes_from_central(self):
        with patch.object(central.urllib.request, 'urlopen', return_value=io.BytesIO(b'jar')), patch('builtins.print'):
            central.verify_central({'group/file.jar': b'jar'})
        with patch.object(central.urllib.request, 'urlopen', return_value=io.BytesIO(b'wrong')):
            with self.assertRaises(RuntimeError):
                central.verify_central({'group/file.jar': b'jar'})


if __name__ == '__main__':
    unittest.main()
