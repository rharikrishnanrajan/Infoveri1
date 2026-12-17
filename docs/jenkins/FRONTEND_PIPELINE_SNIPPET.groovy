stage('Frontend Build & Test') {
    steps {
        dir('frontend') {
            sh 'npm ci'
            sh 'npm run lint'
            sh 'npm test'
            sh 'npm run build'
        }
    }
}

stage('Frontend Docker Build') {
    steps {
        dir('frontend') {
            sh "docker build --build-arg VITE_API_BASE_URL=${params.API_BASE_URL ?: '/api'} -t infoveri/dms-frontend:${env.BUILD_NUMBER} ."
        }
    }
}
