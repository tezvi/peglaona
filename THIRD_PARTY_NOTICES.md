# Third-party data sources

## Radio Browser

Peglaona uses Radio Browser's public station directory through the
project's documented HTTP API. The directory server implementation is
available at <https://github.com/segler-alex/radiobrowser-api-rust>.

## IPRD

Peglaona's optional curated provider reads public country-organized M3U
playlists from the International Public Radio Directory (IPRD):
<https://github.com/iprd-org/iprd>.

IPRD is distributed under the MIT License. Copyright (c) 2025 IPRD
Contributors.

> Permission is hereby granted, free of charge, to any person obtaining a copy
> of this software and associated documentation files (the "Software"), to deal
> in the Software without restriction, including without limitation the rights
> to use, copy, modify, merge, publish, distribute, sublicense, and/or sell
> copies of the Software, and to permit persons to whom the Software is
> furnished to do so, subject to the following conditions:
>
> The above copyright notice and this permission notice shall be included in
> all copies or substantial portions of the Software.
>
> THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR
> IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES OF MERCHANTABILITY,
> FITNESS FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT. IN NO EVENT SHALL THE
> AUTHORS OR COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER
> LIABILITY, WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING FROM,
> OUT OF OR IN CONNECTION WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN THE
> SOFTWARE.

Radio Browser and IPRD directory entries identify streams operated by their
respective broadcasters. Directory metadata licensing does not transfer or
expand rights to the underlying broadcasts.
