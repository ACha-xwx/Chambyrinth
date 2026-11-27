using System;
using System.Diagnostics;
using System.IO;
using System.IO.Compression;
using System.Security.Cryptography;
using System.Text;
using System.Windows.Forms;

internal static class ChambyrinthLauncher
{
    private const int FooterSize = 24;
    private const string Signature = "CHAMB001";

    [STAThread]
    private static int Main()
    {
        try
        {
            string executable = Process.GetCurrentProcess().MainModule.FileName;
            string buildId;
            using (var hash = SHA256.Create())
            using (var file = File.OpenRead(executable))
                buildId = BitConverter.ToString(hash.ComputeHash(file)).Replace("-", "");
            string installRoot = Path.Combine(
                Environment.GetFolderPath(Environment.SpecialFolder.LocalApplicationData),
                "Chambyrinth", "builds", buildId);
            string gameExecutable = Path.Combine(installRoot, "Chambyrinth", "Chambyrinth.exe");

            if (!File.Exists(gameExecutable))
                ExtractPayload(executable, installRoot);

            Process.Start(new ProcessStartInfo
            {
                FileName = gameExecutable,
                WorkingDirectory = Path.GetDirectoryName(gameExecutable),
                UseShellExecute = true
            });
            return 0;
        }
        catch (Exception exception)
        {
            MessageBox.Show(
                "Chambyrinth could not start.\n\n" + exception.Message,
                "Chambyrinth",
                MessageBoxButtons.OK,
                MessageBoxIcon.Error);
            return 1;
        }
    }

    private static void ExtractPayload(string executable, string installRoot)
    {
        string stagingRoot = installRoot + ".extracting-" + Guid.NewGuid().ToString("N");
        Directory.CreateDirectory(stagingRoot);
        try
        {
            Unpack(executable, stagingRoot);
            try { Directory.Move(stagingRoot, installRoot); }
            catch (IOException)
            {
                // Another launch can finish unpacking this exact build first.
                if (!File.Exists(Path.Combine(installRoot, "Chambyrinth", "Chambyrinth.exe"))) throw;
            }
        }
        finally
        {
            if (Directory.Exists(stagingRoot)) Directory.Delete(stagingRoot, true);
        }
    }

    private static void Unpack(string executable, string stagingRoot)
    {
        using (FileStream file = File.OpenRead(executable))
        {
            if (file.Length < FooterSize)
                throw new InvalidDataException("The embedded game archive is missing.");

            file.Seek(-FooterSize, SeekOrigin.End);
            byte[] footer = new byte[FooterSize];
            ReadExactly(file, footer, 0, footer.Length);

            long archiveOffset = BitConverter.ToInt64(footer, 0);
            long archiveLength = BitConverter.ToInt64(footer, 8);
            string signature = Encoding.ASCII.GetString(footer, 16, 8);
            if (signature != Signature || archiveOffset < 0 || archiveLength <= 0 ||
                archiveOffset + archiveLength != file.Length - FooterSize)
                throw new InvalidDataException("The embedded game archive is invalid.");

            using (BoundedStream archiveStream = new BoundedStream(file, archiveOffset, archiveLength))
            using (ZipArchive archive = new ZipArchive(archiveStream, ZipArchiveMode.Read, true))
            {
                string rootPrefix = Path.GetFullPath(stagingRoot) + Path.DirectorySeparatorChar;
                foreach (ZipArchiveEntry entry in archive.Entries)
                {
                    string relativePath = entry.FullName.Replace('/', Path.DirectorySeparatorChar);
                    string destination = Path.GetFullPath(Path.Combine(stagingRoot, relativePath));
                    if (!destination.StartsWith(rootPrefix, StringComparison.OrdinalIgnoreCase))
                        throw new InvalidDataException("The embedded archive contains an invalid path.");

                    if (entry.FullName.EndsWith("/", StringComparison.Ordinal))
                    {
                        Directory.CreateDirectory(destination);
                        continue;
                    }

                    Directory.CreateDirectory(Path.GetDirectoryName(destination));
                    using (Stream input = entry.Open())
                    using (FileStream output = File.Create(destination))
                        input.CopyTo(output);
                }
            }
        }

        if (!File.Exists(Path.Combine(stagingRoot, "Chambyrinth", "Chambyrinth.exe")))
            throw new InvalidDataException("The embedded game files are incomplete.");

    }

    private static void ReadExactly(Stream stream, byte[] buffer, int offset, int count)
    {
        while (count > 0)
        {
            int read = stream.Read(buffer, offset, count);
            if (read == 0)
                throw new EndOfStreamException();
            offset += read;
            count -= read;
        }
    }

    private sealed class BoundedStream : Stream
    {
        private readonly Stream _inner;
        private readonly long _start;
        private readonly long _length;
        private long _position;

        public BoundedStream(Stream inner, long start, long length)
        {
            _inner = inner;
            _start = start;
            _length = length;
        }

        public override bool CanRead { get { return true; } }
        public override bool CanSeek { get { return true; } }
        public override bool CanWrite { get { return false; } }
        public override long Length { get { return _length; } }
        public override long Position
        {
            get { return _position; }
            set { Seek(value, SeekOrigin.Begin); }
        }

        public override int Read(byte[] buffer, int offset, int count)
        {
            int allowed = (int)Math.Min(count, _length - _position);
            if (allowed <= 0)
                return 0;
            _inner.Position = _start + _position;
            int read = _inner.Read(buffer, offset, allowed);
            _position += read;
            return read;
        }

        public override long Seek(long offset, SeekOrigin origin)
        {
            long target = origin == SeekOrigin.Begin
                ? offset
                : origin == SeekOrigin.Current
                    ? _position + offset
                    : _length + offset;
            if (target < 0 || target > _length)
                throw new IOException("Seek is outside the embedded archive.");
            _position = target;
            return target;
        }

        public override void Flush() { }
        public override void SetLength(long value) { throw new NotSupportedException(); }
        public override void Write(byte[] buffer, int offset, int count) { throw new NotSupportedException(); }
    }
}
