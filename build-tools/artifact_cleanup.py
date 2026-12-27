import argparse
import os
import re
import stat
import sys
import xml.etree.ElementTree as ET
from pathlib import Path

from distribution import CLIENTS, LIBRARIES, ROOT, SERVER


VERSION = r"(\d+\.\d+(?:\.\d+)?)"
ARTIFACTS = {
    'client': re.compile(r'ToolVisuals-' + VERSION + r'\+fabric-(\d+(?:\.\d+)+)\.jar', re.IGNORECASE),
    'plugin': re.compile(r'ToolVisualsPlugin-' + VERSION + r'\.jar', re.IGNORECASE),
    'launcher': re.compile(r'ToolLauncher-' + VERSION + r'-win-x64\.exe', re.IGNORECASE),
    'linux': re.compile(r'ToolLauncher-' + VERSION + r'-linux\.jar', re.IGNORECASE),
}


def identify(name):
    for product, pattern in ARTIFACTS.items():
        match = pattern.fullmatch(name)
        if match:
            version, *target = match.groups()
            major, minor, *patch = map(int, version.split('.'))
            return (product, *target), (major, minor, patch[0] if patch else 0)
    return None


def is_link(info):
    return stat.S_ISLNK(info.st_mode) or bool(
        getattr(info, 'st_file_attributes', 0) & stat.FILE_ATTRIBUTE_REPARSE_POINT
    )


def file_in_build(build_dir, path):
    if build_dir not in path.parents or path.resolve() != path:
        raise ValueError(f'File must be inside build without links: {path}')
    for parent in path.parents:
        if is_link(parent.lstat()):
            raise ValueError(f'Linked build directory: {parent}')
        if parent == build_dir:
            break
    info = path.lstat()
    if is_link(info) or not stat.S_ISREG(info.st_mode):
        raise ValueError(f'Expected a regular file: {path}')
    return info


def remove_older_versions(build_dir, built, *, preview=False):
    # Validate all replacements before deleting anything. Never use a staging
    # file as evidence that a replacement is ready.
    replacements = {}
    for path in built:
        if path.parent != build_dir / 'libs' or not (artifact := identify(path.name)):
            raise ValueError(f'Expected a distribution file in build/libs: {path}')
        if file_in_build(build_dir, path).st_size == 0:
            raise ValueError(f'Empty replacement artifact: {path}')
        key, version = artifact
        replacements[key] = max(version, replacements.get(key, version))

    errors = []
    for directory, folders, names in os.walk(build_dir, onerror=errors.append):
        directory = Path(directory)
        for folder in folders[:]:
            try:
                if not is_link((directory / folder).lstat()):
                    continue
            except FileNotFoundError:
                pass
            except OSError as error:
                errors.append(error)
            folders.remove(folder)
        for name in names:
            if not (artifact := identify(name)):
                continue
            key, version = artifact
            if key not in replacements or version >= replacements[key]:
                continue
            path = directory / name
            try:
                info = file_in_build(build_dir, path)
                if not preview:
                    path.unlink()
                print('WOULD_REMOVE' if preview else 'REMOVED', info.st_size, path.relative_to(build_dir))
            except FileNotFoundError:
                continue
            except (OSError, ValueError) as error:
                errors.append(error)
    return errors


def clean_after_build(*built, preview=False):
    try:
        errors = remove_older_versions(ROOT / 'build', built, preview=preview)
    except (OSError, ValueError) as error:
        errors = [error]
    for error in errors:
        print(f'Build artifact cleanup: {error}', file=sys.stderr)
    return not errors


def main():
    parser = argparse.ArgumentParser(description='Remove obsolete ToolVisuals and ToolLauncher distributions from build.')
    group = parser.add_mutually_exclusive_group(required=True)
    group.add_argument('--built', nargs='+', type=Path, help='Distributions successfully produced by this build')
    group.add_argument('--current', action='store_true', help='Use all current local distributions')
    parser.add_argument('--preview', action='store_true')
    args = parser.parse_args()
    if args.current:
        launcher_version = ET.parse(ROOT / 'launcher/ToolLauncher.csproj').findtext('./PropertyGroup/Version')
        built = [*CLIENTS.values(), SERVER, LIBRARIES / f'ToolLauncher-{launcher_version}-win-x64.exe']
        linux = LIBRARIES / f'ToolLauncher-{launcher_version}-linux.jar'
        if linux.is_file():
            built.append(linux)
    else:
        built = [Path(os.path.abspath(path)) for path in args.built]
    succeeded = clean_after_build(*built, preview=args.preview)
    # A locked old artifact should be reported without failing a successful build.
    return 1 if args.current and not succeeded else 0


if __name__ == '__main__':
    sys.exit(main())
